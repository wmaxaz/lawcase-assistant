package com.docassistant.lawcaseassistant.controller;

import com.docassistant.lawcaseassistant.dto.RagQueryRequest;
import com.docassistant.lawcaseassistant.dto.RagQueryResponse;
import com.docassistant.lawcaseassistant.service.RagService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * RAG查询控制器
 * 提供法律案例检索和AI生成建议的API端点
 */
@Slf4j
@RestController
@RequestMapping("/api/rag")
public class RagQueryController {

    private final RagService ragService;

    @Autowired
    public RagQueryController(RagService ragService) {
        this.ragService = ragService;
    }

    /**
     * 处理RAG查询请求
     *
     * @param request RAG查询请求
     * @return RAG查询响应
     */
    @PostMapping("/query")
    public ResponseEntity<RagQueryResponse> query(@Valid @RequestBody RagQueryRequest request) {
        log.info("Received RAG query request: {}", request.getQuery());
        log.debug("Query parameters: topK={}, similarityThreshold={}, includeRawCases={}, generateAnswer={}",
                request.getTopK(), request.getSimilarityThreshold(),
                request.getIncludeRawCases(), request.getGenerateAnswer());

        try {
            RagQueryResponse response = ragService.query(request);
            log.info("RAG query processed successfully, retrieved cases: {}, success: {}",
                    response.getMetadata() != null ? response.getMetadata().getRetrievedCount() : 0,
                    response.getSuccess());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error processing RAG query: {}", e.getMessage(), e);
            RagQueryResponse errorResponse = RagQueryResponse.builder()
                    .success(false)
                    .query(request.getQuery())
                    .errorMessage("处理查询时发生错误: " + e.getMessage())
                    .build();
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 检查RAG服务健康状态
     *
     * @return 健康状态响应
     */
    @GetMapping("/health")
    public ResponseEntity<HealthResponse> health() {
        log.debug("Received health check request");

        try {
            boolean isHealthy = ragService.isHealthy();
            HealthResponse response = new HealthResponse(
                    isHealthy,
                    isHealthy ? "RAG服务运行正常" : "RAG服务异常",
                    System.currentTimeMillis()
            );

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Health check failed: {}", e.getMessage(), e);
            HealthResponse errorResponse = new HealthResponse(
                    false,
                    "健康检查失败: " + e.getMessage(),
                    System.currentTimeMillis()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 测试端点（开发用）
     *
     * @return 测试响应
     */
    @PostMapping("/test")
    public ResponseEntity<TestResponse> testQuery(@RequestBody TestRequest request) {
        log.info("Received test query: {}", request.getQuery());

        RagQueryRequest ragRequest = RagQueryRequest.builder()
                .query(request.getQuery())
                .topK(request.getTopK())
                .similarityThreshold(request.getSimilarityThreshold())
                .build();

        try {
            RagQueryResponse response = ragService.query(ragRequest);
            TestResponse testResponse = new TestResponse(
                    response.getSuccess(),
                    response.getAnswer(),
                    response.getRetrievedCases() != null ? response.getRetrievedCases().size() : 0,
                    response.getMetadata() != null ? response.getMetadata().getTotalTimeMs() : 0,
                    response.getErrorMessage()
            );

            return ResponseEntity.ok(testResponse);

        } catch (Exception e) {
            log.error("Test query failed: {}", e.getMessage(), e);
            TestResponse errorResponse = new TestResponse(
                    false,
                    null,
                    0,
                    0,
                    "测试查询失败: " + e.getMessage()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 健康状态响应对象
     */
    public static class HealthResponse {
        private final boolean healthy;
        private final String message;
        private final long timestamp;

        public HealthResponse(boolean healthy, String message, long timestamp) {
            this.healthy = healthy;
            this.message = message;
            this.timestamp = timestamp;
        }

        public boolean isHealthy() { return healthy; }
        public String getMessage() { return message; }
        public long getTimestamp() { return timestamp; }
    }

    /**
     * 测试请求对象
     */
    public static class TestRequest {
        private String query;
        private Integer topK = 3;
        private Double similarityThreshold = 0.7;

        // Getters and setters
        public String getQuery() { return query; }
        public void setQuery(String query) { this.query = query; }
        public Integer getTopK() { return topK; }
        public void setTopK(Integer topK) { this.topK = topK; }
        public Double getSimilarityThreshold() { return similarityThreshold; }
        public void setSimilarityThreshold(Double similarityThreshold) { this.similarityThreshold = similarityThreshold; }
    }

    /**
     * 测试响应对象
     */
    public static class TestResponse {
        private final boolean success;
        private final String answer;
        private final int retrievedCasesCount;
        private final long processingTimeMs;
        private final String errorMessage;

        public TestResponse(boolean success, String answer, int retrievedCasesCount,
                           long processingTimeMs, String errorMessage) {
            this.success = success;
            this.answer = answer;
            this.retrievedCasesCount = retrievedCasesCount;
            this.processingTimeMs = processingTimeMs;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() { return success; }
        public String getAnswer() { return answer; }
        public int getRetrievedCasesCount() { return retrievedCasesCount; }
        public long getProcessingTimeMs() { return processingTimeMs; }
        public String getErrorMessage() { return errorMessage; }
    }
}