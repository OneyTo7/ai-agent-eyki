//package com.eyki.aiinvestmentadviser.memory;
//
//import java.io.IOException;
//import java.nio.charset.StandardCharsets;
//import java.nio.file.Files;
//import java.nio.file.Path;
//import java.nio.file.StandardCopyOption;
//import java.util.Base64;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.Objects;
//import java.util.stream.Stream;
//
//import tools.jackson.core.JacksonException;
//import tools.jackson.core.type.TypeReference;
//import tools.jackson.databind.ObjectMapper;
//import org.springframework.ai.chat.memory.ChatMemoryRepository;
//import org.springframework.ai.chat.messages.AbstractMessage;
//import org.springframework.ai.chat.messages.AssistantMessage;
//import org.springframework.ai.chat.messages.Message;
//import org.springframework.ai.chat.messages.MessageType;
//import org.springframework.ai.chat.messages.SystemMessage;
//import org.springframework.ai.chat.messages.ToolResponseMessage;
//import org.springframework.ai.chat.messages.UserMessage;
//import org.springframework.util.Assert;
//
/// **
// * 基于文件的对话记忆持久化。
// *
// * <p>每个会话对应目录下的一个 JSON 文件，文件名是 {@code base64url(conversationId) + ".json"}，
// * 文件内容是消息数组。写入采用「临时文件 + 原子 move」的方式，避免写到一半读到损坏数据。
// *
// * <p>Spring AI 的 {@link ChatMemoryRepository#saveAll(String, List)} 语义是<b>整体替换</b>
// * 该会话的全部消息（不是追加），因此实现上直接覆盖写整个文件。
// */
//public class FileChatMemoryRepository implements ChatMemoryRepository {
//
//    /** 默认存储目录（相对应用工作目录）。 */
//    public static final String DEFAULT_BASE_DIR = "file_chat_memory_dir";
//
//    private static final String JSON_SUFFIX = ".json";
//
//    private final Path baseDir;
//    private final ObjectMapper objectMapper = new ObjectMapper();
//
//    public FileChatMemoryRepository() {
//        this(DEFAULT_BASE_DIR);
//    }
//
//    public FileChatMemoryRepository(String baseDir) {
//        this(Path.of(baseDir));
//    }
//
//    public FileChatMemoryRepository(Path baseDir) {
//        Assert.notNull(baseDir, "baseDir must not be null");
//        this.baseDir = baseDir;
//    }
//
//    // ------------------------------------------------------------------ CRUD
//
//    @Override
//    public List<String> findConversationIds() {
//        if (!Files.isDirectory(baseDir)) {
//            return List.of();
//        }
//        try (Stream<Path> files = Files.list(baseDir)) {
//            return files
//                    .filter(p -> p.getFileName().toString().endsWith(JSON_SUFFIX))
//                    .map(this::decodeConversationId)
//                    .filter(Objects::nonNull)
//                    .sorted()
//                    .toList();
//        }
//        catch (IOException e) {
//            throw new StorageException("Failed to list conversations in " + baseDir, e);
//        }
//    }
//
//    @Override
//    public List<Message> findByConversationId(String conversationId) {
//        if (conversationId == null || conversationId.isBlank()) {
//            return List.of();
//        }
//        Path file = fileFor(conversationId);
//        if (!Files.isRegularFile(file)) {
//            return List.of();
//        }
//        try {
//            List<MessageDto> dtos = objectMapper.readValue(file.toFile(), new TypeReference<>() {
//            });
//            return dtos.stream().map(FileChatMemoryRepository::fromDto).toList();
//        }
//        catch (JacksonException e) {
//            throw new StorageException("Failed to read conversation: " + conversationId, e);
//        }
//    }
//
//    @Override
//    public void saveAll(String conversationId, List<Message> messages) {
//        Assert.hasText(conversationId, "conversationId must not be empty");
//        Assert.notNull(messages, "messages must not be null");
//        Assert.noNullElements(messages, "messages must not contain null elements");
//
//        Path file = fileFor(conversationId);
//        try {
//            Files.createDirectories(baseDir);
//            List<MessageDto> dtos = messages.stream().map(FileChatMemoryRepository::toDto).toList();
//
//            // 先写临时文件再原子替换，保证读取方永远看到完整内容
//            Path tmp = Files.createTempFile(baseDir, "mem-", ".tmp");
//            try {
//                objectMapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(), dtos);
//                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
//            }
//            finally {
//                Files.deleteIfExists(tmp);
//            }
//        }
//        catch (IOException | JacksonException e) {
//            throw new StorageException("Failed to save conversation: " + conversationId, e);
//        }
//    }
//
//    @Override
//    public void deleteByConversationId(String conversationId) {
//        if (conversationId == null || conversationId.isBlank()) {
//            return;
//        }
//        try {
//            Files.deleteIfExists(fileFor(conversationId));
//        }
//        catch (IOException e) {
//            throw new StorageException("Failed to delete conversation: " + conversationId, e);
//        }
//    }
//
//    // ----------------------------------------------------------- 序列化映射
//
//    /**
//     * 落盘的统一消息结构：type 作多态判别符，再按类型保存各自扩展字段。
//     * media（图片/文件等）为简化持久化不做保留——会话记忆场景通常只有纯文本。
//     */
//    private record MessageDto(
//            MessageType type,
//            String text,
//            Map<String, Object> metadata,
//            List<AssistantMessage.ToolCall> toolCalls,
//            List<ToolResponseMessage.ToolResponse> responses) {
//    }
//
//    private static MessageDto toDto(Message message) {
//        Map<String, Object> metadata = new HashMap<>(message.getMetadata());
//        // messageType 已由 type 字段承载，剔除避免冗余
//        metadata.remove(AbstractMessage.MESSAGE_TYPE);
//
//        if (message instanceof UserMessage m) {
//            return new MessageDto(MessageType.USER, m.getText(), metadata, List.of(), List.of());
//        }
//        if (message instanceof AssistantMessage m) {
//            return new MessageDto(MessageType.ASSISTANT, m.getText(), metadata, m.getToolCalls(), List.of());
//        }
//        if (message instanceof SystemMessage m) {
//            return new MessageDto(MessageType.SYSTEM, m.getText(), metadata, List.of(), List.of());
//        }
//        if (message instanceof ToolResponseMessage m) {
//            return new MessageDto(MessageType.TOOL, m.getText(), metadata, List.of(), m.getResponses());
//        }
//        throw new IllegalArgumentException("Unsupported message type: " + message.getClass());
//    }
//
//    private static Message fromDto(MessageDto dto) {
//        return switch (dto.type) {
//            case USER -> UserMessage.builder().text(dto.text).metadata(dto.metadata).build();
//            case ASSISTANT -> AssistantMessage.builder()
//                    .content(dto.text)
//                    .properties(dto.metadata)
//                    .toolCalls(dto.toolCalls)
//                    .build();
//            case SYSTEM -> SystemMessage.builder().text(dto.text).metadata(dto.metadata).build();
//            case TOOL -> ToolResponseMessage.builder()
//                    .responses(dto.responses)
//                    .metadata(dto.metadata)
//                    .build();
//        };
//    }
//
//    // ------------------------------------------------------------- 文件操作
//
//    /** 用 base64url 编码 conversationId 作为文件名，避免 id 中的特殊字符破坏路径，且可逆、无冲突。 */
//    private Path fileFor(String conversationId) {
//        String encoded = Base64.getUrlEncoder()
//                .withoutPadding()
//                .encodeToString(conversationId.getBytes(StandardCharsets.UTF_8));
//        return baseDir.resolve(encoded + JSON_SUFFIX);
//    }
//
//    /** 从文件名反解出 conversationId；不是本类生成的文件（编码非法）返回 null。 */
//    private String decodeConversationId(Path file) {
//        String name = file.getFileName().toString();
//        String encoded = name.substring(0, name.length() - JSON_SUFFIX.length());
//        try {
//            return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
//        }
//        catch (IllegalArgumentException e) {
//            return null;
//        }
//    }
//
//    /** 文件读写异常的统一包装。 */
//    public static class StorageException extends RuntimeException {
//        public StorageException(String message, Throwable cause) {
//            super(message, cause);
//        }
//    }
//}
