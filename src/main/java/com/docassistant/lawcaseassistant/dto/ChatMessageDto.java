package com.docassistant.lawcaseassistant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 聊天消息DTO
 * 用于前端展示单条消息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageDto {

    /**
     * 消息类型：USER, AI, SYSTEM
     */
    private MessageType type;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 时间戳（毫秒）
     */
    private long timestamp;

    /**
     * 消息在会话中的序号（从1开始）
     */
    private int sequenceNumber;

    /**
     * 消息类型枚举
     */
    public enum MessageType {
        USER,
        AI,
        SYSTEM
    }
}