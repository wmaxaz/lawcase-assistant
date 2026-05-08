package com.docassistant.lawcaseassistant.exception;

import lombok.Getter;

import java.util.HashMap;
import java.util.Map;

/**
 * RAG业务异常
 * 用于表示RAG处理过程中的业务错误
 */
@Getter
public class RagException extends RuntimeException {

    /**
     * 错误代码
     */
    private final ErrorCode errorCode;

    /**
     * 错误上下文信息
     */
    private final Map<String, Object> context;

    /**
     * 错误代码枚举
     */
    public enum ErrorCode {
        // 向量化相关错误
        VECTORIZATION_FAILED("查询向量化失败"),
        EMBEDDING_MODEL_UNAVAILABLE("嵌入模型不可用"),
        INVALID_QUERY_TEXT("无效的查询文本"),

        // 向量检索相关错误
        RETRIEVAL_FAILED("向量检索失败"),
        CHROMA_CONNECTION_FAILED("Chroma向量数据库连接失败"),
        NO_SIMILAR_CASES_FOUND("未找到相似案例"),

        // 案例详情获取错误
        CASE_DETAILS_FETCH_FAILED("案例详情获取失败"),
        INVALID_CASE_ID("无效的案例ID"),

        // LLM生成错误
        LLM_GENERATION_FAILED("AI回答生成失败"),
        LLM_SERVICE_UNAVAILABLE("AI服务不可用"),
        PROMPT_TEMPLATE_ERROR("提示词模板错误"),

        // 参数验证错误
        INVALID_QUERY_PARAMETERS("无效的查询参数"),
        QUERY_TOO_LONG("查询文本过长"),

        // 系统错误
        INTERNAL_ERROR("系统内部错误");

        private final String description;

        ErrorCode(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    public RagException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.context = new HashMap<>();
    }

    public RagException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.context = new HashMap<>();
    }

    public RagException(ErrorCode errorCode, String message, Map<String, Object> context) {
        super(message);
        this.errorCode = errorCode;
        this.context = context != null ? new HashMap<>(context) : new HashMap<>();
    }

    public RagException(ErrorCode errorCode, String message, Throwable cause, Map<String, Object> context) {
        super(message, cause);
        this.errorCode = errorCode;
        this.context = context != null ? new HashMap<>(context) : new HashMap<>();
    }

    /**
     * 添加上下文信息
     */
    public RagException withContext(String key, Object value) {
        this.context.put(key, value);
        return this;
    }

    /**
     * 获取完整的错误信息
     */
    public String getFullMessage() {
        StringBuilder sb = new StringBuilder();
        sb.append(errorCode.getDescription()).append(": ").append(getMessage());
        if (!context.isEmpty()) {
            sb.append(" [");
            context.forEach((key, value) -> sb.append(key).append("=").append(value).append(", "));
            sb.setLength(sb.length() - 2); // 移除最后的逗号和空格
            sb.append("]");
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return getFullMessage();
    }
}