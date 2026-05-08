package com.docassistant.lawcaseassistant.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonPOJOBuilder;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RAG查询请求DTO
 * 用于接收用户的法律问题查询请求
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RagQueryRequest {

    /**
     * 用户查询文本（自然语言描述的法律问题）
     */
    @NotBlank(message = "查询内容不能为空")
    private String query;

    /**
     * 返回的相似案例数量（top-k）
     * 默认值：5
     */
    @Min(value = 1, message = "topK必须大于等于1")
    @Max(value = 20, message = "topK不能超过20")
    @NotNull(message = "topK不能为空")
    @Builder.Default
    private Integer topK = 5;

    /**
     * 相似度阈值（0.0-1.0）
     * 默认值：0.7
     */
    @Min(value = 0, message = "相似度阈值必须大于等于0")
    @Max(value = 1, message = "相似度阈值必须小于等于1")
    @NotNull(message = "similarityThreshold不能为空")
    @Builder.Default
    private Double similarityThreshold = 0.7;

    /**
     * 是否在响应中包含原始案例详情
     * 默认值：true
     */
    @Builder.Default
    private Boolean includeRawCases = true;

    /**
     * 是否生成AI回答
     * 默认值：true
     */
    @Builder.Default
    private Boolean generateAnswer = true;

    /**
     * 会话ID，用于多轮对话记忆
     * 前端生成UUID，如果不传递则创建匿名会话
     */
    private String sessionId;
}