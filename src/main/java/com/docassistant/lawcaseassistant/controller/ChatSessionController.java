package com.docassistant.lawcaseassistant.controller;

import com.docassistant.lawcaseassistant.dto.ChatMessageDto;
import com.docassistant.lawcaseassistant.dto.ChatSessionDto;
import com.docassistant.lawcaseassistant.service.ChatMemoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/**
 * 聊天会话管理控制器
 * 提供历史会话查看和管理功能
 */
@Slf4j
@RestController
@RequestMapping("/api/chat")
public class ChatSessionController {

    private final ChatMemoryService chatMemoryService;

    @Autowired
    public ChatSessionController(ChatMemoryService chatMemoryService) {
        this.chatMemoryService = chatMemoryService;
    }

    /**
     * 获取所有会话列表
     * @return 会话列表，按最后活动时间倒序排列
     */
    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSessionDto>> getAllSessions() {
        log.debug("Received request to get all chat sessions");

        try {
            List<ChatMemoryService.ChatSessionSummary> summaries = chatMemoryService.getAllSessionSummaries();
            List<ChatSessionDto> sessions = new ArrayList<>(summaries.size());

            for (ChatMemoryService.ChatSessionSummary summary : summaries) {
                // 构建会话DTO
                ChatSessionDto sessionDto = ChatSessionDto.builder()
                        .sessionId(summary.getSessionId())
                        .messageCount(summary.getMessageCount())
                        .lastActivityTime(summary.getLastActivityTime())
                        .createdAt(summary.getLastActivityTime()) // 当前实现中创建时间近似等于最后活动时间
                        .hasHistory(summary.isHasHistory())
                        .title(generateSessionTitle(summary.getSessionId()))
                        .previewText(generatePreviewText(summary.getSessionId()))
                        .build();

                sessions.add(sessionDto);
            }

            log.info("Returning {} chat sessions", sessions.size());
            return ResponseEntity.ok(sessions);

        } catch (Exception e) {
            log.error("Failed to get chat sessions: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().body(new ArrayList<>());
        }
    }

    /**
     * 获取指定会话的详情
     * @param sessionId 会话ID
     * @return 会话详情，包含消息列表
     */
    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<ChatSessionDetailResponse> getSessionDetail(@PathVariable String sessionId) {
        log.debug("Received request to get session detail: {}", sessionId);

        try {
            // 获取会话摘要
            ChatMemoryService.ChatSessionSummary summary = chatMemoryService.getSessionSummary(sessionId);
            if (!summary.isHasHistory()) {
                log.warn("Session {} has no history", sessionId);
                return ResponseEntity.ok(ChatSessionDetailResponse.empty(sessionId));
            }

            // 获取历史消息
            List<dev.langchain4j.data.message.ChatMessage> messages = chatMemoryService.getHistory(sessionId);
            List<ChatMessageDto> messageDtos = convertToMessageDtos(messages);

            // 构建会话DTO
            ChatSessionDto sessionDto = ChatSessionDto.builder()
                    .sessionId(summary.getSessionId())
                    .messageCount(summary.getMessageCount())
                    .lastActivityTime(summary.getLastActivityTime())
                    .createdAt(summary.getLastActivityTime())
                    .hasHistory(summary.isHasHistory())
                    .title(generateSessionTitle(sessionId))
                    .previewText(generatePreviewText(sessionId))
                    .build();

            ChatSessionDetailResponse response = new ChatSessionDetailResponse(
                    true,
                    "Success",
                    sessionDto,
                    messageDtos
            );

            log.info("Returning session detail for {} with {} messages", sessionId, messageDtos.size());
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Failed to get session detail for {}: {}", sessionId, e.getMessage(), e);
            ChatSessionDetailResponse errorResponse = new ChatSessionDetailResponse(
                    false,
                    "获取会话详情失败: " + e.getMessage(),
                    null,
                    new ArrayList<>()
            );
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    /**
     * 删除指定会话
     * @param sessionId 会话ID
     * @return 删除结果
     */
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<DeleteSessionResponse> deleteSession(@PathVariable String sessionId) {
        log.info("Received request to delete session: {}", sessionId);

        try {
            boolean success = chatMemoryService.deleteSession(sessionId);
            if (success) {
                log.info("Successfully deleted session: {}", sessionId);
                return ResponseEntity.ok(new DeleteSessionResponse(true, "会话删除成功", sessionId));
            } else {
                log.warn("Failed to delete session: {}", sessionId);
                return ResponseEntity.ok(new DeleteSessionResponse(false, "会话删除失败", sessionId));
            }
        } catch (Exception e) {
            log.error("Error deleting session {}: {}", sessionId, e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(new DeleteSessionResponse(false, "删除会话时发生错误: " + e.getMessage(), sessionId));
        }
    }

    /**
     * 生成会话标题（基于第一条用户消息）
     */
    private String generateSessionTitle(String sessionId) {
        try {
            List<dev.langchain4j.data.message.ChatMessage> messages = chatMemoryService.getHistory(sessionId);
            for (dev.langchain4j.data.message.ChatMessage message : messages) {
                if (message instanceof dev.langchain4j.data.message.UserMessage) {
                    String text = message.toString();
                    // 提取前50个字符作为标题
                    if (text.length() > 50) {
                        return text.substring(0, 50) + "...";
                    }
                    return text;
                }
            }
        } catch (Exception e) {
            log.debug("Failed to generate title for session {}: {}", sessionId, e.getMessage());
        }
        return "法律咨询会话";
    }

    /**
     * 生成预览文本（最后一条消息的摘要）
     */
    private String generatePreviewText(String sessionId) {
        try {
            List<dev.langchain4j.data.message.ChatMessage> messages = chatMemoryService.getHistory(sessionId);
            if (messages.isEmpty()) {
                return "暂无消息";
            }
            dev.langchain4j.data.message.ChatMessage lastMessage = messages.get(messages.size() - 1);
            String text = lastMessage.toString();
            if (text.length() > 100) {
                return text.substring(0, 100) + "...";
            }
            return text;
        } catch (Exception e) {
            log.debug("Failed to generate preview for session {}: {}", sessionId, e.getMessage());
            return "加载预览失败";
        }
    }

    /**
     * 将LangChain4j ChatMessage转换为DTO
     */
    private List<ChatMessageDto> convertToMessageDtos(List<dev.langchain4j.data.message.ChatMessage> messages) {
        List<ChatMessageDto> dtos = new ArrayList<>(messages.size());
        for (int i = 0; i < messages.size(); i++) {
            dev.langchain4j.data.message.ChatMessage message = messages.get(i);
            ChatMessageDto dto = ChatMessageDto.builder()
                    .sequenceNumber(i + 1)
                    .timestamp(System.currentTimeMillis()) // 注意：当前消息没有时间戳，使用系统时间
                    .content(message.toString())
                    .type(convertMessageType(message))
                    .build();
            dtos.add(dto);
        }
        return dtos;
    }

    /**
     * 转换消息类型
     */
    private ChatMessageDto.MessageType convertMessageType(dev.langchain4j.data.message.ChatMessage message) {
        if (message instanceof dev.langchain4j.data.message.UserMessage) {
            return ChatMessageDto.MessageType.USER;
        } else if (message instanceof dev.langchain4j.data.message.AiMessage) {
            return ChatMessageDto.MessageType.AI;
        } else if (message instanceof dev.langchain4j.data.message.SystemMessage) {
            return ChatMessageDto.MessageType.SYSTEM;
        } else {
            return ChatMessageDto.MessageType.USER; // 默认
        }
    }

    /**
     * 会话详情响应对象
     */
    public static class ChatSessionDetailResponse {
        private final boolean success;
        private final String message;
        private final ChatSessionDto session;
        private final List<ChatMessageDto> messages;

        public ChatSessionDetailResponse(boolean success, String message,
                                         ChatSessionDto session, List<ChatMessageDto> messages) {
            this.success = success;
            this.message = message;
            this.session = session;
            this.messages = messages;
        }

        public static ChatSessionDetailResponse empty(String sessionId) {
            ChatSessionDto emptySession = ChatSessionDto.builder()
                    .sessionId(sessionId)
                    .messageCount(0)
                    .hasHistory(false)
                    .lastActivityTime(System.currentTimeMillis())
                    .createdAt(System.currentTimeMillis())
                    .title("空会话")
                    .previewText("暂无消息")
                    .build();
            return new ChatSessionDetailResponse(true, "会话无历史记录", emptySession, new ArrayList<>());
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public ChatSessionDto getSession() { return session; }
        public List<ChatMessageDto> getMessages() { return messages; }
    }

    /**
     * 删除会话响应对象
     */
    public static class DeleteSessionResponse {
        private final boolean success;
        private final String message;
        private final String sessionId;

        public DeleteSessionResponse(boolean success, String message, String sessionId) {
            this.success = success;
            this.message = message;
            this.sessionId = sessionId;
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public String getSessionId() { return sessionId; }
    }
}