package com.docassistant.lawcaseassistant.controller;

import com.docassistant.lawcaseassistant.service.BatchVectorizationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 批量向量化控制器
 * 提供API端点触发批量向量化处理和获取统计信息
 */
@Slf4j
@RestController
@RequestMapping("/api/batch")
public class BatchVectorizationController {

    private final BatchVectorizationService batchVectorizationService;

    @Autowired
    public BatchVectorizationController(BatchVectorizationService batchVectorizationService) {
        this.batchVectorizationService = batchVectorizationService;
    }

    /**
     * 触发批量向量化处理
     *
     * @return 处理结果
     */
    @PostMapping("/vectorize")
    public ResponseEntity<BatchVectorizationResponse> triggerBatchVectorization() {
        log.info("Received request to trigger batch vectorization");

        try {
            BatchVectorizationService.BatchVectorizationResult result =
                batchVectorizationService.batchVectorizeAllCases();

            BatchVectorizationResponse response = new BatchVectorizationResponse(
                result.getTotalCases(),
                result.getProcessedCases(),
                result.getSuccessCount(),
                result.getFailureCount(),
                result.getFailedCaseIds(),
                result.getElapsedTimeMs(),
                "Batch vectorization completed successfully"
            );

            log.info("Batch vectorization completed: {}", result);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error during batch vectorization: {}", e.getMessage(), e);
            BatchVectorizationResponse errorResponse = new BatchVectorizationResponse(
                0, 0, 0, 0, null, 0,
                "Error during batch vectorization: " + e.getMessage()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 获取Chroma向量存储统计信息
     *
     * @return 统计信息
     */
    @GetMapping("/stats/chroma")
    public ResponseEntity<ChromaStatsResponse> getChromaStats() {
        log.info("Received request for Chroma stats");

        try {
            String stats = batchVectorizationService.getChromaStats();
            int estimatedCount = batchVectorizationService.estimateChromaVectorCount();

            ChromaStatsResponse response = new ChromaStatsResponse(
                stats,
                estimatedCount,
                "Chroma stats retrieved successfully"
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting Chroma stats: {}", e.getMessage(), e);
            ChromaStatsResponse errorResponse = new ChromaStatsResponse(
                "Error: " + e.getMessage(),
                -1,
                "Error retrieving Chroma stats"
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 批量向量化响应对象
     */
    public static class BatchVectorizationResponse {
        private final int totalCases;
        private final int processedCases;
        private final int successCount;
        private final int failureCount;
        private final java.util.List<Long> failedCaseIds;
        private final long elapsedTimeMs;
        private final String message;

        public BatchVectorizationResponse(int totalCases, int processedCases, int successCount,
                                         int failureCount, java.util.List<Long> failedCaseIds,
                                         long elapsedTimeMs, String message) {
            this.totalCases = totalCases;
            this.processedCases = processedCases;
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.failedCaseIds = failedCaseIds;
            this.elapsedTimeMs = elapsedTimeMs;
            this.message = message;
        }

        // Getters
        public int getTotalCases() { return totalCases; }
        public int getProcessedCases() { return processedCases; }
        public int getSuccessCount() { return successCount; }
        public int getFailureCount() { return failureCount; }
        public java.util.List<Long> getFailedCaseIds() { return failedCaseIds; }
        public long getElapsedTimeMs() { return elapsedTimeMs; }
        public String getMessage() { return message; }
    }

    /**
     * Chroma统计信息响应对象
     */
    public static class ChromaStatsResponse {
        private final String stats;
        private final int estimatedVectorCount;
        private final String message;

        public ChromaStatsResponse(String stats, int estimatedVectorCount, String message) {
            this.stats = stats;
            this.estimatedVectorCount = estimatedVectorCount;
            this.message = message;
        }

        // Getters
        public String getStats() { return stats; }
        public int getEstimatedVectorCount() { return estimatedVectorCount; }
        public String getMessage() { return message; }
    }
}