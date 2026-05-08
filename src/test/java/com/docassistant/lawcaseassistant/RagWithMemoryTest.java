package com.docassistant.lawcaseassistant;

import com.docassistant.lawcaseassistant.dto.RagQueryRequest;
import com.docassistant.lawcaseassistant.dto.RagQueryResponse;
import com.docassistant.lawcaseassistant.service.ChatMemoryService;
import com.docassistant.lawcaseassistant.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * RAG多轮对话记忆功能集成测试
 * 测试场景：
 * 1. 单轮查询（无sessionId）- 应创建匿名会话
 * 2. 多轮查询（相同sessionId）- 应保持对话上下文
 * 3. 查询不生成回答（generateAnswer=false）- 不应保存到记忆
 * 注意：本测试需要Redis服务运行，如果Redis不可用则跳过测试
 */
@SpringBootTest
@Disabled("需要Redis服务运行，手动启用")
public class RagWithMemoryTest {

    // 关键：指定使用 JDK 的 HTTP 客户端，解决冲突
    static {
        System.setProperty("langchain4j.http.clientBuilderFactory",
                "dev.langchain4j.http.client.jdk.JdkHttpClientBuilderFactory");
    }

    @Autowired
    private RagService ragService;

    @Autowired
    private ChatMemoryService chatMemoryService;

    private String testSessionId;

    @BeforeEach
    void setUp() {
        // 生成测试会话ID
        testSessionId = "test_session_" + UUID.randomUUID().toString();

        // 清理可能存在的测试数据
        chatMemoryService.clearMemory(testSessionId);

        // 检查Redis连接，如果不可用则跳过测试（通过@Disabled已处理）
    }

    /**
     * 测试单轮查询（无sessionId）
     * 验证：系统应创建匿名会话并正常返回结果
     */
    @Test
    public void testSingleTurnQueryWithoutSessionId() {
        RagQueryRequest request = RagQueryRequest.builder()
                .query("租客擅自转租，房东怎么维权")
                .topK(3)
                .similarityThreshold(0.7)
                .includeRawCases(true)
                .generateAnswer(true)
                // 不传递sessionId，系统应生成匿名会话
                .build();

        RagQueryResponse response = ragService.query(request);

        assertTrue(response.getSuccess());
        assertNotNull(response.getAnswer());
        assertNotNull(response.getRetrievedCases());
        assertTrue(response.getRetrievedCases().size() > 0);

        // 验证响应中不应包含sessionId（当前响应DTO不包含sessionId字段）
        // 主要验证查询成功，不抛出异常
    }

    /**
     * 测试多轮对话（相同sessionId）
     * 场景：用户先问"租客擅自转租，房东怎么维权"，然后追问"那如果租客说不知道是转租呢？"
     * 验证：第二次查询时，AI应能引用第一次的上下文
     */
    @Test
    public void testMultiTurnConversation() {
        // 第一轮查询
        RagQueryRequest firstRequest = RagQueryRequest.builder()
                .query("租客擅自转租，房东怎么维权")
                .topK(3)
                .similarityThreshold(0.7)
                .includeRawCases(false)  // 减少响应大小
                .generateAnswer(true)
                .sessionId(testSessionId)
                .build();

        RagQueryResponse firstResponse = ragService.query(firstRequest);

        assertTrue(firstResponse.getSuccess());
        assertNotNull(firstResponse.getAnswer());

        // 验证第一轮后会话有历史记录
        int firstHistorySize = chatMemoryService.getHistorySize(testSessionId);
        assertTrue(firstHistorySize >= 2, "历史记录应包含用户消息和AI消息");

        // 第二轮查询（追问）
        RagQueryRequest secondRequest = RagQueryRequest.builder()
                .query("那如果租客说不知道是转租呢？")
                .topK(3)
                .similarityThreshold(0.7)
                .includeRawCases(false)
                .generateAnswer(true)
                .sessionId(testSessionId)  // 相同sessionId
                .build();

        RagQueryResponse secondResponse = ragService.query(secondRequest);

        assertTrue(secondResponse.getSuccess());
        assertNotNull(secondResponse.getAnswer());

        // 验证第二轮后历史记录增加
        int secondHistorySize = chatMemoryService.getHistorySize(testSessionId);
        assertTrue(secondHistorySize >= 4, "第二轮后历史记录应包含4条消息（2用户+2AI）");

        // 验证第二轮回答中可能包含对第一轮上下文的引用（基于文本内容判断）
        // 注意：这取决于LLM的实际生成，不是强断言
        String secondAnswer = secondResponse.getAnswer();
        // 可以记录日志查看，但不做断言

        // 获取历史消息验证
        var historyMessages = chatMemoryService.getHistory(testSessionId);
        assertEquals(secondHistorySize, historyMessages.size());

        // 验证消息顺序：用户1 -> AI1 -> 用户2 -> AI2
        // 基于消息类型简单验证
        // 注意：实际实现可能包含系统消息，这里仅验证基本顺序
    }

    /**
     * 测试查询不生成回答（generateAnswer=false）
     * 验证：不应保存消息到记忆
     */
    @Test
    public void testQueryWithoutAnswerGeneration() {
        // 第一次查询，不生成回答
        RagQueryRequest request = RagQueryRequest.builder()
                .query("交通事故责任认定")
                .topK(2)
                .similarityThreshold(0.7)
                .includeRawCases(true)
                .generateAnswer(false)  // 关键：不生成回答
                .sessionId(testSessionId)
                .build();

        RagQueryResponse response = ragService.query(request);

        assertTrue(response.getSuccess());
        assertNull(response.getAnswer());  // 应无AI回答
        assertNotNull(response.getRetrievedCases());

        // 验证记忆为空（因为generateAnswer=false，不应添加消息）
        int historySize = chatMemoryService.getHistorySize(testSessionId);
        assertEquals(0, historySize, "不生成回答时不应保存消息到记忆");
    }

    /**
     * 测试匿名会话（不传递sessionId）
     * 验证：系统应生成匿名sessionId并正常工作
     */
    @Test
    public void testAnonymousSession() {
        // 不传递sessionId
        RagQueryRequest request = RagQueryRequest.builder()
                .query("劳动合同纠纷")
                .topK(2)
                .similarityThreshold(0.7)
                .includeRawCases(true)
                .generateAnswer(true)
                // 不设置sessionId
                .build();

        RagQueryResponse response = ragService.query(request);

        assertTrue(response.getSuccess());
        assertNotNull(response.getAnswer());

        // 无法验证匿名sessionId，因为不暴露在响应中
        // 主要验证不抛出异常
    }

    /**
     * 测试清除记忆功能
     */
    @Test
    public void testClearMemory() {
        // 先添加一些历史
        RagQueryRequest request = RagQueryRequest.builder()
                .query("测试清除记忆")
                .topK(1)
                .similarityThreshold(0.7)
                .includeRawCases(false)
                .generateAnswer(true)
                .sessionId(testSessionId)
                .build();

        ragService.query(request);

        // 验证有历史记录
        int historySize = chatMemoryService.getHistorySize(testSessionId);
        assertTrue(historySize > 0);

        // 清除记忆
        chatMemoryService.clearMemory(testSessionId);

        // 验证记忆被清除
        int clearedHistorySize = chatMemoryService.getHistorySize(testSessionId);
        assertEquals(0, clearedHistorySize);
    }

    /**
     * 测试Redis健康检查
     */
    @Test
    public void testRedisHealthCheck() {
        boolean redisHealthy = chatMemoryService.isRedisConnected();
        assertTrue(redisHealthy, "Redis连接应正常");

        // 同时测试RAG服务健康检查（包含Redis检查）
        boolean ragHealthy = ragService.isHealthy();
        assertTrue(ragHealthy, "RAG服务应健康（Chroma+Redis）");
    }
}