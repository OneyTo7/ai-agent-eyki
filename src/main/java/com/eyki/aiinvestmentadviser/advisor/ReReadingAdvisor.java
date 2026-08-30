package com.eyki.aiinvestmentadviser.advisor;

import java.util.List;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.Ordered;
import reactor.core.publisher.Flux;

public class ReReadingAdvisor implements CallAdvisor, StreamAdvisor {

    /**
     * 位于 SafeValidAdvisor({@link Ordered#HIGHEST_PRECEDENCE})之后、记忆 advisor
     * (HIGHEST_PRECEDENCE + 200)之前:先于记忆历史注入改写本次输入,保证 Re2 只作用于用户问题,
     * 且改写后的消息结构能被记忆 advisor 正确保留。
     */
    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 100;

    @Override
    public int getOrder() {
        return ORDER;
    }

    @Override
    public String getName() {
        return getClass().getSimpleName();
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        return chain.nextCall(before(request));
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return chain.nextStream(before(request));
    }

    /**
     * 应用 Re2 模式:把最后一条用户消息改写为「原文 + Read the question again: 原文」。
     * 用 {@link Prompt#augmentUserMessage(String)} 只替换用户消息文本,
     * 保留 system 消息、消息角色与聊天参数;无用户消息时原样放行。
     */
    private ChatClientRequest before(ChatClientRequest request) {
        String userText = lastUserText(request.prompt());
        if (userText == null || userText.isBlank()) {
            return request;
        }
        String newUserText = String.format("%s%nRead the question again: %s", userText, userText);
        Prompt newPrompt = request.prompt().augmentUserMessage(newUserText);
        return ChatClientRequest.builder().prompt(newPrompt).context(request.context()).build();
    }

    /** 取最后一条用户消息的文本(本次新输入;system/历史消息不在其列)。 */
    private String lastUserText(Prompt prompt) {
        List<Message> messages = prompt.getInstructions();
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i) instanceof UserMessage userMessage) {
                return userMessage.getText();
            }
        }
        return null;
    }
}
