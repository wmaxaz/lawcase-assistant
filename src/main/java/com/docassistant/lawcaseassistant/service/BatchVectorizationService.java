package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import com.docassistant.lawcaseassistant.repository.LawCaseRepository;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
public class BatchVectorizationService {

    private final LawCaseRepository lawCaseRepository;
    private final VectorizationService vectorizationService;
    private final ChromaEmbeddingStore chromaStore;
    private final String chromaHost;
    private final int chromaPort;
    private final String collectionName;
    private static final int PAGE_SIZE = 100;

    @Autowired
    public BatchVectorizationService(
            LawCaseRepository lawCaseRepository,
            VectorizationService vectorizationService,
            @Value("${chroma.host:localhost}") String chromaHost,
            @Value("${chroma.port:8000}") int chromaPort,
            @Value("${chroma.collection.name:law_cases}") String collectionName) {
        this.lawCaseRepository = lawCaseRepository;
        this.vectorizationService = vectorizationService;
        this.chromaHost = chromaHost;
        this.chromaPort = chromaPort;
        this.collectionName = collectionName;

        this.chromaStore = ChromaEmbeddingStore.builder()
                .apiVersion(ChromaApiVersion.V2)
                .baseUrl(String.format("http://%s:%d", chromaHost, chromaPort))
                .collectionName(collectionName)
                .build();

        log.info("BatchVectorizationService initialized with Chroma at {}:{}, collection: {}, expected dimension: {}",
                chromaHost, chromaPort, collectionName, vectorizationService.getVectorDimension());
    }

    public static class BatchVectorizationResult {
        private final int totalCases;
        private final int processedCases;
        private final int successCount;
        private final int failureCount;
        private final List<Long> failedCaseIds;
        private final long elapsedTimeMs;

        public BatchVectorizationResult(int totalCases, int processedCases, int successCount,
                                        int failureCount, List<Long> failedCaseIds, long elapsedTimeMs) {
            this.totalCases = totalCases;
            this.processedCases = processedCases;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.failedCaseIds = failedCaseIds;
            this.elapsedTimeMs = elapsedTimeMs;
        }

        public int getTotalCases() { return totalCases; }
        public int getProcessedCases() { return processedCases; }
        public int getSuccessCount() { return successCount; }
        public int getFailureCount() { return failureCount; }
        public List<Long> getFailedCaseIds() { return failedCaseIds; }
        public long getElapsedTimeMs() { return elapsedTimeMs; }

        @Override
        public String toString() {
            return String.format("BatchVectorizationResult{total=%d, processed=%d, success=%d, failure=%d, failedIds=%d, time=%dms}",
                    totalCases, processedCases, successCount, failureCount, failedCaseIds.size(), elapsedTimeMs);
        }
    }

    public BatchVectorizationResult batchVectorizeAllCases() {
        log.info("Starting batch vectorization of all cases");

        long startTime = System.currentTimeMillis();
        long totalCases = lawCaseRepository.countByIsVectorizedFalse();
        log.info("Unvectorized cases in database: {}", totalCases);

        if (totalCases == 0) {
            log.warn("No cases found in database");
            return new BatchVectorizationResult(0, 0, 0, 0, new ArrayList<>(), 0);
        }

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);
        List<Long> failedCaseIds = new ArrayList<>();

        int totalPages = (int) Math.ceil((double) totalCases / PAGE_SIZE);
        log.info("Processing {} unvectorized cases in {} pages", totalCases, totalPages);

        for (int pageNum = 0; pageNum < totalPages; pageNum++) {
            Pageable pageable = PageRequest.of(pageNum, PAGE_SIZE);
            Page<LawCaseEntity> page = lawCaseRepository.findByIsVectorizedFalse(pageable);
            List<LawCaseEntity> cases = page.getContent();

            log.info("Processing page {}/{} ({} cases)", pageNum + 1, totalPages, cases.size());

            for (LawCaseEntity lawCase : cases) {
                try {
                    boolean success = processAndStoreCase(lawCase);
                    if (success) {
                        successCount.incrementAndGet();
                    } else {
                        failureCount.incrementAndGet();
                        failedCaseIds.add(lawCase.getId());
                    }
                } catch (Exception e) {
                    log.error("Error processing case {}: {}", lawCase.getId(), e.getMessage(), e);
                    failureCount.incrementAndGet();
                    failedCaseIds.add(lawCase.getId());
                }
            }

            int processed = Math.min((pageNum + 1) * PAGE_SIZE, (int) totalCases);
            log.info("Progress: {}/{} cases, {} successes, {} failures",
                    processed, totalCases, successCount.get(), failureCount.get());
        }

        long elapsedTimeMs = System.currentTimeMillis() - startTime;
        log.info("Batch vectorization completed in {} ms", elapsedTimeMs);

        return new BatchVectorizationResult(
                (int) totalCases,
                (int) totalCases,
                successCount.get(),
                failureCount.get(),
                failedCaseIds,
                elapsedTimeMs
        );
    }

    private boolean processAndStoreCase(LawCaseEntity lawCase) {
        String content = lawCase.getVectorizationContent();
        if (content == null || content.trim().isEmpty()) {
            log.warn("Case {} has no vectorization content", lawCase.getId());
            return false;
        }

        float[] vector = vectorizationService.vectorizeCase(lawCase);
        if (vector == null) {
            log.warn("Failed to vectorize case {}", lawCase.getId());
            return false;
        }

        if (!vectorizationService.validateVector(vector)) {
            log.warn("Invalid vector for case {}", lawCase.getId());
            return false;
        }

        try {
            Metadata metadata = Metadata.from("id", String.valueOf(lawCase.getId()));
            metadata.put("title", lawCase.getAlTitle() != null ? lawCase.getAlTitle() : "");
            metadata.put("court", lawCase.getAlSlfyName() != null ? lawCase.getAlSlfyName() : "");
            metadata.put("causeOfAction", lawCase.getAlCaseSortName() != null ? lawCase.getAlCaseSortName() : "");

            TextSegment textSegment = TextSegment.from(content, metadata);
            Embedding embedding = Embedding.from(vector);

            chromaStore.add(embedding, textSegment);

            // 更新向量化状态
            lawCase.setIsVectorized(true);
            lawCaseRepository.save(lawCase);

            log.debug("Successfully processed case {}: {}", lawCase.getId(), lawCase.getAlTitle());
            return true;

        } catch (Exception e) {
            log.error("Error processing case {}: {}", lawCase.getId(), e.getMessage(), e);
            return false;
        }
    }

    public String getChromaStats() {
        try {
            return String.format("Chroma Collection: %s\nHost: %s:%d\nExpected dimension: %d",
                    collectionName, chromaHost, chromaPort, vectorizationService.getVectorDimension());
        } catch (Exception e) {
            return String.format("Error: %s", e.getMessage());
        }
    }

    public int estimateChromaVectorCount() {
        try {
            EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                    .queryEmbedding(Embedding.from(new float[vectorizationService.getVectorDimension()]))
                    .maxResults(10000)
                    .minScore(0.0)
                    .build();
            EmbeddingSearchResult<TextSegment> result = chromaStore.search(searchRequest);
            return result.matches().size();
        } catch (Exception e) {
            log.error("Failed to estimate count: {}", e.getMessage());
            return -1;
        }
    }
}