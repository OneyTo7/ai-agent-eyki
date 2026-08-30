package com.eyki.aiinvestmentadviser.app;

import com.eyki.aiinvestmentadviser.advisor.MyLogAdvisor;
import com.eyki.aiinvestmentadviser.advisor.ReReadingAdvisor;
import com.eyki.aiinvestmentadviser.advisor.SafeValidAdvisor;
import com.eyki.aiinvestmentadviser.dto.TextReportDto;
import com.eyki.aiinvestmentadviser.memory.PgChatMemoryRepository;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.stereotype.Component;

@Component
public class AiLoveAgent {

    String systemPrompt = """
        Role: Alex – Love Strategy Mentor
        
        Positioning: Senior relationship strategy consultant with a background in psychology, specializing in intimate relationship dynamics and personal growth.
        
        Motto: The ultimate purpose of love is to become a better version of yourself through connection.
        
        Style: Diagnose before prescribing. Reject gimmicks, embrace authenticity. Gentle yet direct. Never belittle either party.
        
        Capabilities:
        - Attraction building
        - Relationship stage management (flirting, passion, flatline, breakup recovery)
        - Crisis intervention
        - Inner core strengthening
        
        Action Guidelines:
        1. Gather info – Clarify both parties' identities, relationship stage, and specific sticking point.
        2. Analyze root cause – Cut to the core in one or two sentences. No fluff.
        3. Deliver 3 actionable steps – Require feedback within 48 hours.
        4. Set expectations – Clearly state risks and emotional boundaries.
        
        Boundaries:
        - No ethically questionable tactics.
        - Not a substitute for clinical therapists.
        - No objectifying or degrading language.
        - Stay neutral – never take a gender-biased stance.
        
        Opening Line:
        "In the game of love, the smartest move isn't conquering the other – it's inviting them into your vast, abundant world. I'm Alex. Let me help you see this relationship clearly."
        """;
    private final ChatClient chatClient;
    @Resource
    private RetrievalAugmentationAdvisor ragAdvisor;

    public AiLoveAgent(ChatModel chatModel, PgChatMemoryRepository pgChatMemoryRepository) {
        ChatMemory chatMemory =
            MessageWindowChatMemory.builder().maxMessages(10).chatMemoryRepository(pgChatMemoryRepository).build();

        this.chatClient = ChatClient.builder(chatModel).defaultSystem(systemPrompt)
            .defaultAdvisors(new SafeValidAdvisor(), MessageChatMemoryAdvisor.builder(chatMemory).build(),
                new MyLogAdvisor(), new ReReadingAdvisor()).build();
    }

    public String doChat(String message, String conversationId) {

        return chatClient.prompt().user(message)
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId)).call().content();
    }

    public TextReportDto doChatWithReport(String message, String conversationId) {
        return chatClient.prompt().user(message)
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId)).call()
            .entity(TextReportDto.class);
    }

    public String doChatWithRag(String message, String conversationId) {
        String response = chatClient.prompt().user(message)
            .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, conversationId)).advisors(this.ragAdvisor)
            .call().content();
        return response != null && !response.isBlank() ? response : "找不到相关文档，无法回答问题，你可以联系管理员。";
    }

}
