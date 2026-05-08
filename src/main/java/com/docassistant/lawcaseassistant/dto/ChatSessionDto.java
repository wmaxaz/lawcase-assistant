package com.docassistant.lawcaseassistant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 聊天会话DTO
 * 用于前端展示会话列表和详情
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatSessionDto {

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 会话标题（基于第一条用户消息生成）
     */
    private String title;

    /**
     * 消息数量
     */
    private int messageCount;

    /**
     * 最后活动时间戳（毫秒）
     */
    private long lastActivityTime;

    /**
     * 创建时间戳（毫秒）
     * 注意：当前实现中创建时间近似等于最后活动时间
     */
    private long createdAt;

    /**
     * 是否包含历史记录
     */
    private boolean hasHistory;

    /**
     * 预览文本（最后一条消息的摘要）
     */
    private String previewText;
}