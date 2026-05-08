package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.entity.LawCaseEntity;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.data.embedding.Embedding;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 向量化服务
 * 负责将法律案例文本转换为向量表示，使用阿里云 text-embedding-v4 模型
 *
 * 功能：
 * 1. 单个案例向量化
 * 2. 批量案例向量化
 * 3. 文本内容向量化
 * 4. 支持并发处理提高效率
 */
@Slf4j
@Service
public class VectorizationService {

    private final EmbeddingModel embeddingModel;
    private final ExecutorService executorService;

    // 批量处理配置
    private static final int BATCH_SIZE = 50; // 每次API调用处理的案例数量
    private static final int MAX_CONCURRENT_BATCHES = 3; // 最大并发批次
    private static final int RETRY_MAX_ATTEMPTS = 3; // 最大重试次数
    private static final long RETRY_DELAY_MS = 1000; // 重试延迟（毫秒）

    @Autowired
    public VectorizationService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
        this.executorService = Executors.newFixedThreadPool(MAX_CONCURRENT_BATCHES);
        log.info("VectorizationService initialized with batchSize={}, maxConcurrentBatches={}",
                BATCH_SIZE, MAX_CONCURRENT_BATCHES);
    }

    /**
     * 向量化单个案例
     *
     * @param lawCase 法律案例实体
     * @return 向量数组（1536维），如果失败返回null
     */
    public float[] vectorizeCase(LawCaseEntity lawCase) {
        if (lawCase == null) {
            log.warn("Attempted to vectorize null case");
            return null;
        }

        String textContent = lawCase.getVectorizationContent();
        if (textContent == null || textContent.trim().isEmpty()) {
            log.warn("Case {} has no vectorization content", lawCase.getId());
            return null;
        }

        log.debug("Vectorizing case {}: {}", lawCase.getId(), lawCase.getAlTitle());
        return vectorizeText(textContent);
    }

    /**
     * 向量化文本内容
     *
     * @param text 要向量化的文本
     * @return 向量数组（1536维），如果失败返回null
     */
    public float[] vectorizeText(String text) {
        if (text == null || text.trim().isEmpty()) {
            log.warn("Attempted to vectorize empty text");
            return null;
        }

        // 如果文本过长，进行截断（DeepSeek模型可能有token限制）
        String processedText = truncateTextIfNeeded(text, 8000);

        try {
            Response<Embedding> response = embeddingModel.embed(processedText);
            float[] vector = response.content().vector();

            log.debug("Text vectorized successfully, vector dimension: {}", vector.length);
            return vector;
        } catch (Exception e) {
            log.error("Failed to vectorize text: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 批量向量化案例列表（同步版本）
     *
     * @param cases 案例列表
     * @return 向量列表，与输入列表顺序对应，失败案例对应null
     */
    public List<float[]> batchVectorizeSync(List<LawCaseEntity> cases) {
        if (cases == null || cases.isEmpty()) {
            log.warn("Attempted to batch vectorize empty case list");
            return new ArrayList<>();
        }

        log.info("Starting batch vectorization for {} cases", cases.size());
        List<float[]> vectors = new ArrayList<>(cases.size());
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        // 分批处理
        for (int i = 0; i < cases.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, cases.size());
            List<LawCaseEntity> batch = cases.subList(i, end);

            log.debug("Processing batch {}-{} of {}", i, end - 1, cases.size());

            // 向量化批次
            List<float[]> batchVectors = vectorizeBatch(batch, successCount, failureCount);
            vectors.addAll(batchVectors);

            // 进度日志
            if (end % 100 == 0 || end == cases.size()) {
                log.info("Batch vectorization progress: {}/{} cases processed, {} successes, {} failures",
                        end, cases.size(), successCount.get(), failureCount.get());
            }
        }

        log.info("Batch vectorization completed: {} total, {} successes, {} failures",
                cases.size(), successCount.get(), failureCount.get());
        return vectors;
    }

    /**
     * 批量向量化案例列表（异步版本）
     *
     * @param cases 案例列表
     * @return CompletableFuture，完成后返回向量列表
     */
    public CompletableFuture<List<float[]>> batchVectorizeAsync(List<LawCaseEntity> cases) {
        return CompletableFuture.supplyAsync(() -> batchVectorizeSync(cases), executorService);
    }

    /**
     * 向量化单个批次（带重试机制）
     */
    private List<float[]> vectorizeBatch(List<LawCaseEntity> batch,
                                         AtomicInteger successCount,
                                         AtomicInteger failureCount) {
        List<float[]> batchVectors = new ArrayList<>(batch.size());

        for (LawCaseEntity lawCase : batch) {
            float[] vector = null;
            int attempt = 0;

            // 重试机制
            while (attempt < RETRY_MAX_ATTEMPTS && vector == null) {
                try {
                    vector = vectorizeCase(lawCase);
                    if (vector == null) {
                        attempt++;
                        if (attempt < RETRY_MAX_ATTEMPTS) {
                            log.warn("Vectorization failed for case {}, attempt {}/{}, retrying...",
                                    lawCase.getId(), attempt, RETRY_MAX_ATTEMPTS);
                            Thread.sleep(RETRY_DELAY_MS);
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.error("Vectorization interrupted for case {}", lawCase.getId(), e);
                    break;
                } catch (Exception e) {
                    attempt++;
                    log.error("Error vectorizing case {} on attempt {}/{}: {}",
                            lawCase.getId(), attempt, RETRY_MAX_ATTEMPTS, e.getMessage());
                    if (attempt < RETRY_MAX_ATTEMPTS) {
                        try {
                            Thread.sleep(RETRY_DELAY_MS);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
            }

            if (vector != null) {
                successCount.incrementAndGet();
            } else {
                failureCount.incrementAndGet();
                log.error("Failed to vectorize case {} after {} attempts: {}",
                        lawCase.getId(), RETRY_MAX_ATTEMPTS, lawCase.getAlTitle());
            }

            batchVectors.add(vector);
        }

        return batchVectors;
    }

    /**
     * 获取向量维度
     *
     * @return 向量维度（应为1024）
     */
    public int getVectorDimension() {
        return 1024;  // 从 1536 改为 1024
    }

    /**
     * 获取已处理的案例统计
     *
     * @param vectors 向量列表
     * @return 成功向量化的数量
     */
    public int countSuccessfulVectors(List<float[]> vectors) {
        if (vectors == null) {
            return 0;
        }
        return (int) vectors.stream().filter(v -> v != null).count();
    }

    /**
     * 关闭线程池资源
     */
    public void shutdown() {
        log.info("Shutting down VectorizationService executor");
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(30, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 如果需要，截断文本（避免超过模型token限制）
     */
    private String truncateTextIfNeeded(String text, int maxCharacters) {
        if (text.length() <= maxCharacters) {
            return text;
        }

        // 保留前maxCharacters个字符，并添加截断提示
        String truncated = text.substring(0, maxCharacters);
        log.warn("Text truncated from {} to {} characters", text.length(), maxCharacters);
        return truncated + "... [内容截断]";
    }

    /**
     * 验证向量格式是否正确
     *
     * @param vector 向量数组
     * @return 是否有效
     */
    public boolean validateVector(float[] vector) {
        if (vector == null || vector.length != getVectorDimension()) {
            return false;
        }

        // 检查向量是否全零（可能表示失败）
        boolean allZero = true;
        for (float value : vector) {
            if (value != 0.0f) {
                allZero = false;
                break;
            }
        }

        return !allZero;
    }
}