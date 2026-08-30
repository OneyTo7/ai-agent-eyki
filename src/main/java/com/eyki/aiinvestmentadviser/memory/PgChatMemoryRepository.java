package com.eyki.aiinvestmentadviser.memory;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AbstractMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;

/**
 * PostgreSQL 对话记忆持久化。
 *
 * <p>每个会话对应 {@code chat_memory} 表中的一行，messages 以 JSONB 数组存储。
 * 写入采用 UPSERT 语义（{@code INSERT ... ON CONFLICT DO UPDATE}），适用
 * Spring AI {@link ChatMemoryRepository#saveAll(String, List)} 的整体替换约定。
 *
 * <p>表结构：
 * <pre>{@code
 * conversation_id  VARCHAR(255) PRIMARY KEY
 * messages         JSONB         NOT NULL
 * updated_at       TIMESTAMPTZ   DEFAULT CURRENT_TIMESTAMP
 * }</pre>
 */
@Repository
public class PgChatMemoryRepository implements ChatMemoryRepository {

    private static final String TABLE_NAME = "chat_memory";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PgChatMemoryRepository(JdbcTemplate jdbcTemplate) {
        Assert.notNull(jdbcTemplate, "jdbcTemplate must not be null");
        this.jdbcTemplate = jdbcTemplate;
        createTableIfNotExists();
    }

    /** 自动建表（幂等）。 */
    private void createTableIfNotExists() {
        jdbcTemplate.execute(String.format("""
            CREATE TABLE IF NOT EXISTS %s (
                conversation_id VARCHAR(255) PRIMARY KEY,
                messages        JSONB           NOT NULL,
                updated_at      TIMESTAMPTZ     DEFAULT CURRENT_TIMESTAMP
            )
            """, TABLE_NAME));
    }

    // ------------------------------------------------------------------ CRUD

    @Override
    public List<String> findConversationIds() {
        return jdbcTemplate.queryForList(
                "SELECT conversation_id FROM " + TABLE_NAME + " ORDER BY updated_at DESC",
                String.class);
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return List.of();
        }
        String json = jdbcTemplate.query(
                "SELECT messages::text FROM " + TABLE_NAME + " WHERE conversation_id = ?",
                rs -> rs.next() ? rs.getString(1) : null,
                conversationId);
        if (json == null) {
            return List.of();
        }
        try {
            List<MessageDto> dtos = objectMapper.readValue(json, new TypeReference<>() {
            });
            return dtos.stream().map(PgChatMemoryRepository::fromDto).toList();
        }
        catch (JacksonException e) {
            throw new StorageException("Failed to read conversation: " + conversationId, e);
        }
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        Assert.hasText(conversationId, "conversationId must not be empty");
        Assert.notNull(messages, "messages must not be null");
        Assert.noNullElements(messages, "messages must not contain null elements");

        List<MessageDto> dtos = messages.stream().map(PgChatMemoryRepository::toDto).toList();
        try {
            String json = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(dtos);
            Timestamp now = Timestamp.from(Instant.now());
            jdbcTemplate.update(
                    "INSERT INTO " + TABLE_NAME + " (conversation_id, messages, updated_at) VALUES (?, ?::jsonb, ?) "
                            + "ON CONFLICT (conversation_id) DO UPDATE SET messages = ?::jsonb, updated_at = ?",
                    conversationId, json, now, json, now);
        }
        catch (JacksonException e) {
            throw new StorageException("Failed to serialize messages for conversation: " + conversationId, e);
        }
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM " + TABLE_NAME + " WHERE conversation_id = ?", conversationId);
    }

    // --------------------------------------------------------- Message DTO

    /**
     * 与 {@link FileChatMemoryRepository.MessageDto} 相同的序列化结构。
     * type 作多态判别符，按类型保存各自扩展字段。
     */
    private record MessageDto(
            MessageType type,
            String text,
            Map<String, Object> metadata,
            List<AssistantMessage.ToolCall> toolCalls,
            List<ToolResponseMessage.ToolResponse> responses) {
    }

    private static MessageDto toDto(Message message) {
        Map<String, Object> metadata = new HashMap<>(message.getMetadata());
        // messageType 已由 type 字段承载，剔除避免冗余
        metadata.remove(AbstractMessage.MESSAGE_TYPE);

        if (message instanceof UserMessage m) {
            return new MessageDto(MessageType.USER, m.getText(), metadata, List.of(), List.of());
        }
        if (message instanceof AssistantMessage m) {
            return new MessageDto(MessageType.ASSISTANT, m.getText(), metadata, m.getToolCalls(), List.of());
        }
        if (message instanceof SystemMessage m) {
            return new MessageDto(MessageType.SYSTEM, m.getText(), metadata, List.of(), List.of());
        }
        if (message instanceof ToolResponseMessage m) {
            return new MessageDto(MessageType.TOOL, m.getText(), metadata, List.of(), m.getResponses());
        }
        throw new IllegalArgumentException("Unsupported message type: " + message.getClass());
    }

    private static Message fromDto(MessageDto dto) {
        return switch (dto.type) {
            case USER -> UserMessage.builder().text(dto.text).metadata(dto.metadata).build();
            case ASSISTANT -> AssistantMessage.builder()
                    .content(dto.text)
                    .properties(dto.metadata)
                    .toolCalls(dto.toolCalls)
                    .build();
            case SYSTEM -> SystemMessage.builder().text(dto.text).metadata(dto.metadata).build();
            case TOOL -> ToolResponseMessage.builder()
                    .responses(dto.responses)
                    .metadata(dto.metadata)
                    .build();
        };
    }

    // ------------------------------------------------------------- 异常包装

    /** 数据库读写异常的统一包装。 */
    public static class StorageException extends RuntimeException {
        public StorageException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}