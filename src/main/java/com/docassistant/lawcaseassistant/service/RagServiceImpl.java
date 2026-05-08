package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.dto.RagQueryRequest;
import com.docassistant.lawcaseassistant.dto.RagQueryResponse;
import com.docassistant.lawcaseassistant.dto.RetrievedCaseDto;
import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import com.docassistant.lawcaseassistant.repository.LawCaseRepository;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.chroma.ChromaApiVersion;
import dev.langchain4j.store.embedding.chroma.ChromaEmbeddingStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * RAG服务实现类
 */
@Slf4j
@Service
public class RagServiceImpl implements RagService {

    private final VectorizationService vectorizationService;
    private final LawCaseRepository lawCaseRepository;
    private final ChatModel chatModel;
    private final PromptTemplateService promptTemplateService;
    private final ChatMemoryService chatMemoryService;
    private final SystemMaintenanceTools systemMaintenanceTools;
    private final String chromaHost;
    private final int chromaPort;
    private final String collectionName;
    private ChromaEmbeddingStore chromaStore;
    private MaintenanceAssistant maintenanceAssistant;

    @Autowired
    public RagServiceImpl(
            VectorizationService vectorizationService,
            LawCaseRepository lawCaseRepository,
            ChatModel chatModel,
            PromptTemplateService promptTemplateService,
            ChatMemoryService chatMemoryService,
            SystemMaintenanceTools systemMaintenanceTools,
            @Value("${chroma.host:localhost}") String chromaHost,
            @Value("${chroma.port:8000}") int chromaPort,
            @Value("${chroma.collection.name:law_cases}") String collectionName) {
        this.vectorizationService = vectorizationService;
        this.lawCaseRepository = lawCaseRepository;
        this.chatModel = chatModel;
        this.promptTemplateService = promptTemplateService;
        this.chatMemoryService = chatMemoryService;
        this.systemMaintenanceTools = systemMaintenanceTools;
        this.chromaHost = chromaHost;
        this.chromaPort = chromaPort;
        this.collectionName = collectionName;
    }

    /**
     * AI服务接口：让LLM自主判断是否调用维护工具
     */
    interface MaintenanceAssistant {
        @SystemMessage("你是一个法律案例库维护助手。当用户询问关于案例更新、同步向量库、" +
                "检查新数据等维护相关问题时，使用提供的工具来检查和同步数据。对于与维护无关的普通法律咨询，" +
                "不要调用任何工具，直接回复 MAINTAIN_QUERY_FALSE。")
        String chat(String userMessage);
    }

    @PostConstruct
    public void init() {
        try {
            this.chromaStore = ChromaEmbeddingStore.builder()
                    .apiVersion(ChromaApiVersion.V2)
                    .baseUrl(String.format("http://%s:%d", chromaHost, chromaPort))
                    .collectionName(collectionName)
                    .build();

            // 初始化维护工具AI服务
            this.maintenanceAssistant = AiServices.builder(MaintenanceAssistant.class)
                    .chatModel(chatModel)
                    .tools(systemMaintenanceTools)
                    .build();

            log.info("RagService initialized with Chroma at {}:{}, collection: {}",
                    chromaHost, chromaPort, collectionName);
        } catch (Exception e) {
            log.error("Failed to initialize RagService: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to initialize RagService", e);
        }
    }

    @Override
    public RagQueryResponse query(RagQueryRequest request) {
        long startTime = System.currentTimeMillis();
        log.info("Processing RAG query: {}, sessionId: {}", request.getQuery(), request.getSessionId());

        try {
            // 1. 参数验证
            validateRequest(request);

            // 2. 尝试让AI自主判断是否需要进行系统维护操作
            RagQueryResponse maintenanceResponse = tryMaintenanceQuery(request, startTime);
            if (maintenanceResponse != null) {
                return maintenanceResponse;
            }

            // 3. 处理会话记忆
            String sessionId = chatMemoryService.ensureSessionId(request.getSessionId());
            List<dev.langchain4j.data.message.ChatMessage> historyMessages = null;
            if (request.getGenerateAnswer()) {
                // 获取历史消息（在添加当前消息之前）
                historyMessages = chatMemoryService.getHistory(sessionId);
                // 添加当前用户消息到记忆
                chatMemoryService.addUserMessage(sessionId, request.getQuery());
            }

            // 4. 查询向量化
            long vectorizationStart = System.currentTimeMillis();
            float[] queryVector = vectorizeQuery(request.getQuery());
            long vectorizationTime = System.currentTimeMillis() - vectorizationStart;

            // 5. 向量检索
            long retrievalStart = System.currentTimeMillis();
            List<EmbeddingMatch<TextSegment>> embeddingMatches = searchSimilarCases(
                    queryVector, request.getTopK(), request.getSimilarityThreshold());
            long retrievalTime = System.currentTimeMillis() - retrievalStart;

            // 6. 获取案例详情
            List<RetrievedCaseDto> retrievedCases = retrieveCaseDetails(embeddingMatches);

            // 7. LLM生成回答
            String answer = null;
            long generationTime = 0L;
            if (request.getGenerateAnswer() && !retrievedCases.isEmpty()) {
                long generationStart = System.currentTimeMillis();
                answer = generateAnswer(request.getQuery(), retrievedCases, historyMessages);
                generationTime = System.currentTimeMillis() - generationStart;

                // 添加AI回答到记忆
                if (answer != null) {
                    chatMemoryService.addAiMessage(sessionId, answer);
                }
            }

            // 8. 构建响应
            long totalTime = System.currentTimeMillis() - startTime;
            return buildSuccessResponse(request, answer, retrievedCases,
                    vectorizationTime, retrievalTime, generationTime, totalTime);

        } catch (Exception e) {
            log.error("Error processing RAG query: {}", e.getMessage(), e);
            return buildErrorResponse(request, e.getMessage());
        }
    }

    @Override
    public boolean isHealthy() {
        boolean chromaHealthy = false;
        boolean redisHealthy = false;

        try {
            // 检查Chroma连接
            if (chromaStore == null) {
                log.warn("Chroma store not initialized");
            } else {
                // 尝试搜索一个空向量来测试连接
                float[] testVector = new float[vectorizationService.getVectorDimension()];
                Arrays.fill(testVector, 0.0f);
                Embedding testEmbedding = Embedding.from(testVector);
                EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                        .queryEmbedding(testEmbedding)
                        .maxResults(1)
                        .build();
                chromaStore.search(searchRequest);
                chromaHealthy = true;
                log.debug("Chroma health check passed");
            }
        } catch (Exception e) {
            log.warn("Chroma health check failed: {}", e.getMessage());
        }

        try {
            // 检查Redis连接
            redisHealthy = chatMemoryService.isRedisConnected();
            if (redisHealthy) {
                log.debug("Redis health check passed");
            } else {
                log.warn("Redis health check failed");
            }
        } catch (Exception e) {
            log.warn("Redis health check failed with exception: {}", e.getMessage());
        }

        // 两者都需要健康才算服务健康
        return chromaHealthy && redisHealthy;
    }

    // ========== 维护工具路由 ==========

    /**
     * 尝试让AI自主判断是否需要执行系统维护操作
     * 如果AI调用了维护工具，返回对应的响应；否则返回null继续正常RAG流程
     */
    private RagQueryResponse tryMaintenanceQuery(RagQueryRequest request, long startTime) {
        try {
            systemMaintenanceTools.resetToolExecuted();
            String toolResponse = maintenanceAssistant.chat(request.getQuery());

            if (systemMaintenanceTools.isToolExecuted()) {
                log.info("Maintenance tool was executed for query: {}", request.getQuery());
                long totalTime = System.currentTimeMillis() - startTime;
                return buildToolResponse(request, toolResponse, totalTime);
            }

            // 未调用工具，继续正常RAG流程
            return null;

        } catch (Exception e) {
            log.warn("Maintenance tool check failed, falling back to RAG: {}", e.getMessage());
            return null;
        }
    }

    private RagQueryResponse buildToolResponse(RagQueryRequest request, String answer, long totalTime) {
        RagQueryResponse.ResponseMetadata metadata = RagQueryResponse.ResponseMetadata.builder()
                .totalTimeMs(totalTime)
                .retrievedCount(0)
                .filteredCount(0)
                .chatModel("deepseek-chat")
                .build();

        return RagQueryResponse.builder()
                .success(true)
                .query(request.getQuery())
                .answer(answer)
                .metadata(metadata)
                .timestamp(LocalDateTime.now())
                .build();
    }

    // ========== 私有方法 ==========

    private void validateRequest(RagQueryRequest request) {
        if (request.getQuery() == null || request.getQuery().trim().isEmpty()) {
            throw new IllegalArgumentException("查询内容不能为空");
        }
        if (request.getTopK() < 1 || request.getTopK() > 20) {
            throw new IllegalArgumentException("topK必须在1-20之间");
        }
        if (request.getSimilarityThreshold() < 0.0 || request.getSimilarityThreshold() > 1.0) {
            throw new IllegalArgumentException("相似度阈值必须在0.0-1.0之间");
        }
    }

    private float[] vectorizeQuery(String query) {
        log.debug("Vectorizing query: {}", query);
        float[] vector = vectorizationService.vectorizeText(query);
        if (vector == null) {
            throw new RuntimeException("查询向量化失败");
        }
        log.debug("Query vectorized successfully, dimension: {}", vector.length);
        return vector;
    }

    private List<EmbeddingMatch<TextSegment>> searchSimilarCases(
            float[] queryVector, int topK, double similarityThreshold) {
        log.debug("Searching similar cases, topK={}, threshold={}", topK, similarityThreshold);

        Embedding queryEmbedding = Embedding.from(queryVector);
        EmbeddingSearchRequest searchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(topK * 2) // 获取更多结果以便过滤
                .minScore(similarityThreshold)
                .build();

        EmbeddingSearchResult<TextSegment> searchResult = chromaStore.search(searchRequest);
        List<EmbeddingMatch<TextSegment>> matches = searchResult.matches();

        log.info("Found {} similar cases (after threshold filtering)", matches.size());
        return matches;
    }

    private List<RetrievedCaseDto> retrieveCaseDetails(List<EmbeddingMatch<TextSegment>> embeddingMatches) {
        if (embeddingMatches.isEmpty()) {
            return Collections.emptyList();
        }

        // 提取案例ID
        List<Long> caseIds = embeddingMatches.stream()
                .map(match -> {
                    Metadata metadata = match.embedded().metadata();
                    String idStr = metadata.getString("id");
                    return idStr != null ? Long.parseLong(idStr) : null;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        if (caseIds.isEmpty()) {
            log.warn("No valid case IDs found in embedding matches");
            return Collections.emptyList();
        }

        // 从数据库获取完整案例详情
        List<LawCaseEntity> cases = lawCaseRepository.findAllById(caseIds);
        Map<Long, LawCaseEntity> caseMap = cases.stream()
                .collect(Collectors.toMap(LawCaseEntity::getId, c -> c));

        // 构建DTO列表，保持与匹配结果相同的顺序
        List<RetrievedCaseDto> retrievedCases = new ArrayList<>();
        for (EmbeddingMatch<TextSegment> match : embeddingMatches) {
            Metadata metadata = match.embedded().metadata();
            String idStr = metadata.getString("id");
            if (idStr == null) continue;

            Long caseId = Long.parseLong(idStr);
            LawCaseEntity lawCase = caseMap.get(caseId);
            if (lawCase == null) continue;

            RetrievedCaseDto dto = convertToDto(lawCase, match.score());
            retrievedCases.add(dto);
        }

        log.debug("Retrieved {} case details", retrievedCases.size());
        return retrievedCases;
    }

    // 在 convertToDto 方法中，修改以下字段：

    private List<String> extractKeyPoints(LawCaseEntity lawCase) {
        List<String> keyPoints = new ArrayList<>();
        String summary = lawCase.getAlCpyz();
        if (summary != null && !summary.isEmpty()) {
            // 按句子分割
            String[] sentences = summary.split("[。！？；]");
            for (String sentence : sentences) {
                String trimmed = sentence.trim();
                if (!trimmed.isEmpty() && trimmed.length() > 10) {
                    keyPoints.add(trimmed);
                    if (keyPoints.size() >= 3) break;
                }
            }
        }
        return keyPoints;
    }

    private RetrievedCaseDto convertToDto(LawCaseEntity lawCase, double similarityScore) {
        // 转换日期
        LocalDateTime judgmentDate = null;
        if (lawCase.getAlZsDate() != null && !lawCase.getAlZsDate().isEmpty()) {
            try {
                String dateStr = lawCase.getAlZsDate().replace('.', '-');
                judgmentDate = LocalDateTime.parse(dateStr + "T00:00:00");
            } catch (Exception e) {
                log.warn("Failed to parse date: {}", lawCase.getAlZsDate());
            }
        }

        return RetrievedCaseDto.builder()
                .id(lawCase.getId())
                .title(lawCase.getAlTitle())
                .court(lawCase.getAlSlfyName())
                .causeOfAction(lawCase.getAlCaseSortName())
                .judgmentDate(judgmentDate)  // LocalDateTime 类型
                .similarityScore(similarityScore)
                .summary(lawCase.getAlCpyz())
                .basicFacts(lawCase.getAlJbaq())
                .judgmentResult(lawCase.getAlCpjg())
                .legalBasis(lawCase.getAlGlsy())  // 使用 alGlsy
                .keyPoints(extractKeyPoints(lawCase))  // 这个方法已经存在
                .build();
    }

    // 辅助方法：截断过长的文本
    private String truncateText(String text, int maxLength) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }



    private String generateAnswer(String query, List<RetrievedCaseDto> retrievedCases) {
        return generateAnswer(query, retrievedCases, null);
    }

    private String generateAnswer(String query, List<RetrievedCaseDto> retrievedCases, List<ChatMessage> historyMessages) {
        log.debug("Generating answer for query with {} retrieved cases, history messages: {}",
                retrievedCases.size(), historyMessages != null ? historyMessages.size() : 0);

        // 使用PromptTemplateService构建提示词
        String prompt;
        if (historyMessages != null && !historyMessages.isEmpty()) {
            prompt = promptTemplateService.buildLegalQueryPromptWithHistory(query, retrievedCases, historyMessages);
        } else {
            prompt = promptTemplateService.buildLegalQueryPrompt(query, retrievedCases);
        }

        try {
            // LangChain4j 1.12.2 使用 chat() 方法
            String answer = chatModel.chat(prompt);
            log.debug("Generated answer length: {} characters", answer.length());
            return answer;
        } catch (Exception e) {
            log.error("Failed to generate answer: {}", e.getMessage(), e);
            return "生成回答时发生错误：" + e.getMessage();
        }
    }


    private RagQueryResponse buildSuccessResponse(
            RagQueryRequest request,
            String answer,
            List<RetrievedCaseDto> retrievedCases,
            long vectorizationTime,
            long retrievalTime,
            long generationTime,
            long totalTime) {

        RagQueryResponse.ResponseMetadata metadata = RagQueryResponse.ResponseMetadata.builder()
                .retrievalTimeMs(retrievalTime)
                .generationTimeMs(generationTime)
                .totalTimeMs(totalTime)
                .retrievedCount(retrievedCases.size())
                .filteredCount(retrievedCases.size())
                .vectorDimension(vectorizationService.getVectorDimension())
                .embeddingModel("text-embedding-v4")
                .chatModel("deepseek-chat")
                .build();

        return RagQueryResponse.builder()
                .success(true)
                .query(request.getQuery())
                .answer(answer)
                .retrievedCases(request.getIncludeRawCases() ? retrievedCases : null)
                .metadata(metadata)
                .timestamp(LocalDateTime.now())
                .build();
    }

    private RagQueryResponse buildErrorResponse(RagQueryRequest request, String errorMessage) {
        return RagQueryResponse.builder()
                .success(false)
                .query(request.getQuery())
                .errorMessage(errorMessage)
                .timestamp(LocalDateTime.now())
                .build();
    }
}