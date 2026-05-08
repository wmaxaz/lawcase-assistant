package com.docassistant.lawcaseassistant.config;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 基于Spring Data Redis的自定义聊天记忆存储实现
 * 使用Redis作为持久化存储，支持TTL过期
 */
@Slf4j
@Component
public class SpringRedisChatMemoryStore implements ChatMemoryStore {

    private static final String KEY_PREFIX = "chat:memory:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final Duration ttl;

    @Autowired
    public SpringRedisChatMemoryStore(
            @Qualifier("chatMemoryRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            @Value("${chat.memory.ttl-minutes:1440}") int ttlMinutes) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofMinutes(ttlMinutes);
        log.info("Initialized SpringRedisChatMemoryStore with TTL: {} minutes", ttlMinutes);
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        String key = getKey(memoryId);
        try {
            @SuppressWarnings("unchecked")
            List<ChatMessage> messages = (List<ChatMessage>) redisTemplate.opsForValue().get(key);
            if (messages == null) {
                log.debug("No messages found for memoryId: {}", memoryId);
                return new ArrayList<>();
            }
            log.debug("Retrieved {} messages for memoryId: {}", messages.size(), memoryId);
            return new ArrayList<>(messages); // 返回副本
        } catch (Exception e) {
            log.error("Failed to get messages for memoryId: {}", memoryId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String key = getKey(memoryId);
        try {
            if (messages == null || messages.isEmpty()) {
                // 如果消息列表为空，删除键
                deleteMessages(memoryId);
                log.debug("Cleared messages for memoryId: {}", memoryId);
            } else {
                // 存储消息列表，设置TTL
                redisTemplate.opsForValue().set(key, new ArrayList<>(messages), ttl.toMinutes(), TimeUnit.MINUTES);
                log.debug("Updated {} messages for memoryId: {}", messages.size(), memoryId);
            }
        } catch (Exception e) {
            log.error("Failed to update messages for memoryId: {}", memoryId, e);
            // 不抛出异常，避免影响主流程
        }
    }

    @Override
    public void deleteMessages(Object memoryId) {
        String key = getKey(memoryId);
        try {
            Boolean deleted = redisTemplate.delete(key);
            if (Boolean.TRUE.equals(deleted)) {
                log.debug("Deleted messages for memoryId: {}", memoryId);
            } else {
                log.debug("No messages to delete for memoryId: {}", memoryId);
            }
        } catch (Exception e) {
            log.error("Failed to delete messages for memoryId: {}", memoryId, e);
            // 不抛出异常，避免影响主流程
        }
    }

    /**
     * 检查Redis连接是否正常
     */
    public boolean isConnected() {
        try {
            String testKey = KEY_PREFIX + "health_check";
            redisTemplate.opsForValue().set(testKey, "test", 1, TimeUnit.MINUTES);
            redisTemplate.delete(testKey);
            return true;
        } catch (Exception e) {
            log.warn("Redis connection check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 清除所有聊天记忆（用于测试和清理）
     */
    public void clearAll() {
        try {
            String pattern = KEY_PREFIX + "*";
            var keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                log.info("Cleared {} chat memory keys", keys.size());
            }
        } catch (Exception e) {
            log.error("Failed to clear all chat memory", e);
        }
    }

    /**
     * 获取所有会话ID
     * @return 会话ID列表（不包含前缀）
     */
    public List<String> getAllSessionIds() {
        try {
            String pattern = KEY_PREFIX + "*";
            var keys = redisTemplate.keys(pattern);
            if (keys == null || keys.isEmpty()) {
                return new ArrayList<>();
            }
            // 去除前缀，返回纯会话ID
            List<String> sessionIds = new ArrayList<>(keys.size());
            for (String key : keys) {
                if (key.startsWith(KEY_PREFIX)) {
                    sessionIds.add(key.substring(KEY_PREFIX.length()));
                }
            }
            log.debug("Retrieved {} session IDs", sessionIds.size());
            return sessionIds;
        } catch (Exception e) {
            log.error("Failed to get all session IDs", e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取会话的消息数量
     * @param memoryId 会话ID
     * @return 消息数量，如果会话不存在返回0
     */
    public int getMessageCount(Object memoryId) {
        List<ChatMessage> messages = getMessages(memoryId);
        return messages.size();
    }

    private String getKey(Object memoryId) {
        if (memoryId == null) {
            throw new IllegalArgumentException("memoryId cannot be null");
        }
        return KEY_PREFIX + memoryId.toString();
    }
}