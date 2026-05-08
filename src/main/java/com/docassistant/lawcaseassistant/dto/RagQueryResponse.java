package com.docassistant.lawcaseassistant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * RAG查询响应DTO
 * 包含AI生成的回答和检索到的相关案例
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagQueryResponse {

    /**
     * 请求是否成功处理
     */
    private Boolean success;

    /**
     * 用户原始查询
     */
    private String query;

    /**
     * AI生成的回答（基于检索到的案例）
     */
    private String answer;

    /**
     * 检索到的相似案例列表
     */
    private List<RetrievedCaseDto> retrievedCases;

    /**
     * 响应元数据（处理时间、统计信息等）
     */
    private ResponseMetadata metadata;

    /**
     * 错误信息（如果success=false）
     */
    private String errorMessage;

    /**
     * 响应时间戳
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    /**
     * 响应元数据内部类
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResponseMetadata {
        /**
         * 向量检索时间（毫秒）
         */
        private Long retrievalTimeMs;

        /**
         * LLM生成时间（毫秒）
         */
        private Long generationTimeMs;

        /**
         * 总处理时间（毫秒）
         */
        private Long totalTimeMs;

        /**
         * 检索到的案例数量
         */
        private Integer retrievedCount;

        /**
         * 过滤后返回的案例数量（基于相似度阈值）
         */
        private Integer filteredCount;

        /**
         * 向量维度
         */
        private Integer vectorDimension;

        /**
         * 使用的模型信息
         */
        private String embeddingModel;
        private String chatModel;
    }
}