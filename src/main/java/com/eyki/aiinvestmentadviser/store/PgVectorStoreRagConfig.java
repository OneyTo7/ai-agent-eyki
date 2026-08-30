package com.eyki.aiinvestmentadviser.store;

import com.eyki.aiinvestmentadviser.etl.MyMarkdownReader;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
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
    public RetrievalAugmentationAdvisor retrievalAugmentationAdvisor(VectorStore vectorStore) {
        return RetrievalAugmentationAdvisor.builder()
            .documentRetriever(VectorStoreDocumentRetriever.builder().vectorStore(vectorStore).topK(5).build()).build();
    }

    @Configuration
    static class DataInitializer {

        @Resource
        private MyMarkdownReader myMarkdownReader;

        @Resource
        private PgVectorStore pgVectorStore;

        @PostConstruct
        void init() {
            if (pgVectorStore.similaritySearch("init_test").isEmpty()) {
                pgVectorStore.add(myMarkdownReader.loadMarkdown());
            }
        }
    }
}