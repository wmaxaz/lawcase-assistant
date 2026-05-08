package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.dto.RagQueryRequest;
import com.docassistant.lawcaseassistant.dto.RagQueryResponse;

/**
 * RAG（检索增强生成）服务接口
 * 负责处理用户查询的完整RAG流程：
 * 1. 查询向量化
 * 2. 向量检索（Chroma）
 * 3. 案例详情获取（MySQL）
 * 4. LLM生成回答（DeepSeek）
 */
public interface RagService {

    /**
     * 处理RAG查询请求
     *
     * @param request RAG查询请求
     * @return RAG查询响应
     */
    RagQueryResponse query(RagQueryRequest request);

    /**
     * 检查RAG服务健康状态
     *
     * @return 服务是否健康
     */
    boolean isHealthy();
}