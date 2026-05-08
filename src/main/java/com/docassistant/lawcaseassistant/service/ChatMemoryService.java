package com.docassistant.lawcaseassistant.service;

import com.docassistant.lawcaseassistant.config.SpringRedisChatMemoryStore;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 聊天记忆服务
 * 管理对话历史，支持多轮对话记忆
 */
@Slf4j
@Service
public class ChatMemoryService {

    private final ChatMemoryProvider chatMemoryProvider;
    private final SpringRedisChatMemoryStore redisChatMemoryStore;

    @Autowired
    public ChatMemoryService(ChatMemoryProvider chatMemoryProvider, SpringRedisChatMemoryStore redisChatMemoryStore) {
        this.chatMemoryProvider = chatMemoryProvider;
        this.redisChatMemoryStore = redisChatMemoryStore;
    }

    /**
     * 获取或创建聊天记忆
     * @param sessionId 会话ID，如果为空则生成匿名ID
     * @return 有效的会话ID
     */
    public String ensureSessionId(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            // 生成匿名会话ID（格式：anonymous_<uuid>）
            String anonymousId = "anonymous_" + UUID.randomUUID().toString();
            log.debug("Generated anonymous sessionId: {}", anonymousId);
            return anonymousId;
        }
        return sessionId;
    }

    /**
     * 获取指定会话的聊天记忆
     */
    public ChatMemory getChatMemory(String sessionId) {
        String validSessionId = ensureSessionId(sessionId);
        return chatMemoryProvider.get(validSessionId);
    }

    /**
     * 获取历史对话消息
     */
    public List<ChatMessage> getHistory(String sessionId) {
        ChatMemory chatMemory = getChatMemory(sessionId);
        return chatMemory.messages();
    }

    /**
     * 添加用户消息到记忆
     */
    public void addUserMessage(String sessionId, String message) {
        ChatMemory chatMemory = getChatMemory(sessionId);
        chatMemory.add(UserMessage.from(message));
        log.debug("Added user message to session {}: {}", sessionId,
                  message.length() > 50 ? message.substring(0, 50) + "..." : message);
    }

    /**
     * 添加AI消息到记忆
     */
    public void addAiMessage(String sessionId, String message) {
        ChatMemory chatMemory = getChatMemory(sessionId);
        chatMemory.add(AiMessage.from(message));
        log.debug("Added AI message to session {}: {}", sessionId,
                  message.length() > 50 ? message.substring(0, 50) + "..." : message);
    }

    /**
     * 添加系统消息到记忆（可选）
     */
    public void addSystemMessage(String sessionId, String message) {
        ChatMemory chatMemory = getChatMemory(sessionId);
        chatMemory.add(SystemMessage.from(message));
        log.debug("Added system message to session {}: {}", sessionId,
                  message.length() > 50 ? message.substring(0, 50) + "..." : message);
    }

    /**
     * 清除指定会话的记忆
     */
    public void clearMemory(String sessionId) {
        if (sessionId != null && !sessionId.trim().isEmpty()) {
            ChatMemory chatMemory = chatMemoryProvider.get(sessionId);
            chatMemory.clear();
            log.info("Cleared memory for session: {}", sessionId);
        }
    }

    /**
     * 获取会话中的最后一条AI消息（用于测试和验证）
     */
    public String getLastAiMessage(String sessionId) {
        List<ChatMessage> messages = getHistory(sessionId);
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage message = messages.get(i);
            if (message instanceof AiMessage) {
                return message.toString(); // ((AiMessage) message).text();
            }
        }
        return null;
    }

    /**
     * 获取会话中的最后一条用户消息（用于测试和验证）
     */
    public String getLastUserMessage(String sessionId) {
        List<ChatMessage> messages = getHistory(sessionId);
        for (int i = messages.size() - 1; i >= 0; i--) {
            ChatMessage message = messages.get(i);
            if (message instanceof UserMessage) {
                return message.toString(); // ((UserMessage) message).text();
            }
        }
        return null;
    }

    /**
     * 检查会话是否有历史记录
     */
    public boolean hasHistory(String sessionId) {
        List<ChatMessage> messages = getHistory(sessionId);
        return !messages.isEmpty();
    }

    /**
     * 获取历史记录大小
     */
    public int getHistorySize(String sessionId) {
        return getHistory(sessionId).size();
    }

    /**
     * 检查Redis连接是否正常
     * @return 连接正常返回true，否则返回false
     */
    public boolean isRedisConnected() {
        return redisChatMemoryStore.isConnected();
    }

    /**
     * 获取所有会话ID
     * @return 会话ID列表
     */
    public List<String> getAllSessionIds() {
        return redisChatMemoryStore.getAllSessionIds();
    }

    /**
     * 获取会话摘要信息
     * @param sessionId 会话ID
     * @return 会话摘要对象，包含会话ID、消息数量、是否有历史记录等信息
     */
    public ChatSessionSummary getSessionSummary(String sessionId) {
        List<ChatMessage> messages = getHistory(sessionId);
        int messageCount = messages.size();
        boolean hasHistory = !messages.isEmpty();

        // 尝试获取最后一条消息的时间戳（如果消息包含时间信息）
        // 注意：当前ChatMessage不包含时间戳，这里使用系统时间作为占位
        long lastActivityTime = System.currentTimeMillis();

        return new ChatSessionSummary(sessionId, messageCount, hasHistory, lastActivityTime);
    }

    /**
     * 获取所有会话的摘要列表
     * @return 会话摘要列表
     */
    public List<ChatSessionSummary> getAllSessionSummaries() {
        List<String> sessionIds = getAllSessionIds();
        List<ChatSessionSummary> summaries = new ArrayList<>(sessionIds.size());

        for (String sessionId : sessionIds) {
            summaries.add(getSessionSummary(sessionId));
        }

        // 按最后活动时间倒序排序（最新的在前）
        summaries.sort((a, b) -> Long.compare(b.getLastActivityTime(), a.getLastActivityTime()));
        return summaries;
    }

    /**
     * 删除指定会话
     * @param sessionId 会话ID
     * @return 是否删除成功
     */
    public boolean deleteSession(String sessionId) {
        try {
            redisChatMemoryStore.deleteMessages(sessionId);
            log.info("Deleted session: {}", sessionId);
            return true;
        } catch (Exception e) {
            log.error("Failed to delete session: {}", sessionId, e);
            return false;
        }
    }

    /**
     * 会话摘要内部类
     */
    public static class ChatSessionSummary {
        private final String sessionId;
        private final int messageCount;
        private final boolean hasHistory;
        private final long lastActivityTime;

        public ChatSessionSummary(String sessionId, int messageCount, boolean hasHistory, long lastActivityTime) {
            this.sessionId = sessionId;
            this.messageCount = messageCount;
            this.hasHistory = hasHistory;
            this.lastActivityTime = lastActivityTime;
        }

        public String getSessionId() { return sessionId; }
        public int getMessageCount() { return messageCount; }
        public boolean isHasHistory() { return hasHistory; }
        public long getLastActivityTime() { return lastActivityTime; }
    }
}