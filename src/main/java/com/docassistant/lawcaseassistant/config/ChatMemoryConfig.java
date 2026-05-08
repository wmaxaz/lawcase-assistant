package com.docassistant.lawcaseassistant.config;

import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.memory.chat.TokenWindowChatMemory;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * 聊天记忆配置类
 * 配置Redis作为聊天记忆存储后端
 */
@Configuration
public class ChatMemoryConfig {

    @Value("${chat.memory.max-messages:10}")
    private int maxMessages;

    @Value("${chat.memory.ttl-minutes:1440}")
    private int ttlMinutes;

    /**
     * 配置RedisTemplate用于聊天记忆存储
     * 使用Jackson序列化器处理ChatMessage对象
     */
    @Bean
    public RedisTemplate<String, Object> chatMemoryRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
        redisTemplate.setConnectionFactory(redisConnectionFactory);

        // Key使用字符串序列化
        redisTemplate.setKeySerializer(new StringRedisSerializer());

        // Value使用Jackson序列化，支持复杂对象
        GenericJackson2JsonRedisSerializer jacksonSerializer = new GenericJackson2JsonRedisSerializer();
        redisTemplate.setValueSerializer(jacksonSerializer);
        redisTemplate.setHashValueSerializer(jacksonSerializer);

        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }

    /**
     * 配置ChatMemoryProvider
     * 为每个会话提供独立的MessageWindowChatMemory
     * 使用SpringRedisChatMemoryStore作为存储后端
     */
    @Bean
    public ChatMemoryProvider chatMemoryProvider(ChatMemoryStore chatMemoryStore) {
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(maxMessages)
                .chatMemoryStore(chatMemoryStore)
                .build();
    }

    /**
     * 备选：基于Token数量的聊天记忆（如果需要限制token数）
     */
    // @Bean
    // public ChatMemoryProvider tokenBasedChatMemoryProvider(ChatMemoryStore chatMemoryStore) {
    //     return memoryId -> TokenWindowChatMemory.builder()
    //             .id(memoryId)
    //             .maxTokens(2000)
    //             .chatMemoryStore(chatMemoryStore)
    //             .build();
    // }
}