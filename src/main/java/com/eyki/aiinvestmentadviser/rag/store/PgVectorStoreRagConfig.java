package com.eyki.aiinvestmentadviser.rag.store;

import com.eyki.aiinvestmentadviser.rag.etl.MyMarkdownReader;
import com.eyki.aiinvestmentadviser.rag.etl.MyTokenTextSplitter;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import java.util.List;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.generation.augmentation.QueryAugmenter;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RAG 配置：检索增强顾问 + 知识库自动初始化。
 *
 * <p>VectorStore 由 spring-ai-starter-vector-store-pgvector 自动配置创建，
 * 默认表名 {@code vector_store}。
 */
@Configuration
public class PgVectorStoreRagConfig {
    @Bean
    QueryAugmenter queryAugmenter() {
        PromptTemplate emptyContextPromptTemplate = new PromptTemplate("""
            用户的问题是: {query}

            如果检索到的文档中没有相关信息，你必须直接回答"找不到相关文档，无法回答问题，你可以联系管理员。"，不要自己编造答案。
            """);
        return ContextualQueryAugmenter.builder().allowEmptyContext(true)
            .emptyContextPromptTemplate(emptyContextPromptTemplate).build();
    }

    @Bean
    VectorStoreDocumentRetriever vectorStoreDocumentRetriever(VectorStore vectorStore) {
        return VectorStoreDocumentRetriever.builder().vectorStore(vectorStore).topK(3).build();
    }

    @Bean
    RetrievalAugmentationAdvisor retrievalAugmentationAdvisor(
        VectorStoreDocumentRetriever vectorStoreDocumentRetriever) {
        return RetrievalAugmentationAdvisor.builder().documentRetriever(vectorStoreDocumentRetriever)
            .queryAugmenter(queryAugmenter()).build();
    }

    @Configuration
    static class DataInitializer {

        @Resource
        private MyMarkdownReader myMarkdownReader;

        @Resource
        private PgVectorStore pgVectorStore;

        @Resource
        private MyTokenTextSplitter myTokenTextSplitter;

        @PostConstruct
        void init() {
            if (pgVectorStore.similaritySearch("init_test").isEmpty()) {
                List<Document> documents = myMarkdownReader.loadMarkdown();
                documents = myTokenTextSplitter.splitDocuments(documents);
                pgVectorStore.add(documents);
            }
        }
    }
}