package com.eyki.aiinvestmentadviser.advisor;

import java.util.concurrent.atomic.AtomicReference;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Slf4j
@Component
public class MyLogAdvisor implements CallAdvisor, StreamAdvisor {

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest chatClientRequest, CallAdvisorChain callAdvisorChain) {
        ChatClientResponse response = callAdvisorChain.nextCall(chatClientRequest);
        logTokens(response.chatResponse() != null ? response.chatResponse().getMetadata().getUsage() : null);
        return response;
    }

    /**
     * 流式场景不能对响应流调用 blockLast()(会订阅消费整条流再二次返回,导致重复执行/报错)。
     * 改为:流式过程中记录最后一份非空 usage(OpenAI 系在末尾 chunk 才携带完整 usage),
     * 流完成后统一打印。若调用方提前取消订阅,doOnComplete 不会触发——属可接受行为。
     */
    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest chatClientRequest,
        StreamAdvisorChain streamAdvisorChain) {
        AtomicReference<Integer> totalTokens = new AtomicReference<>();
        return streamAdvisorChain.nextStream(chatClientRequest)
            .doOnNext(response -> {
                if (response.chatResponse() == null) {
                    return;
                }
                Usage usage = response.chatResponse().getMetadata().getUsage();
                if (usage != null) {
                    totalTokens.set(usage.getTotalTokens());
                }
            })
            .doOnComplete(() -> log.info("tokenCount={}", totalTokens.get()));
    }

    private void logTokens(Usage usage) {
        if (usage != null && usage.getTotalTokens() != null) {
            log.info("tokenCount={}", usage.getTotalTokens());
        }
    }

    @Override
    public String getName() {
        return "MyLogAdvisor";
    }

    @Override
    public int getOrder() {
        return 500;
    }
}
