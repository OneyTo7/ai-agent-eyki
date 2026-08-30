package com.eyki.aiinvestmentadviser.store;

import com.eyki.aiinvestmentadviser.etl.MyMarkdownReader;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * PostgreSQL + pgvector 向量库配置。
 *
 * <p>数据持久化在 PostgreSQL 中，不再依赖本地 JSON 文件。
 *
 * <p>首次启动时自动检测是否已有向量数据，没有则从 markdown 文档 embedding 导入。
 */
@Configuration
public class PgVectorStoreConfig {

    @Resource
    private EmbeddingModel embeddingModel;

    @Bean
    @Primary
    public VectorStore loveVectorStore(JdbcTemplate jdbcTemplate) {
        return PgVectorStore.builder(jdbcTemplate, embeddingModel).vectorTableName("love_docs").schemaName("public")
            .initializeSchema(true).build();
    }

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