//package com.eyki.aiinvestmentadviser.store;
//
//import com.eyki.aiinvestmentadviser.etl.MyMarkdownReader;
//import jakarta.annotation.PostConstruct;
//import jakarta.annotation.Resource;
//import java.io.File;
//import org.springframework.ai.embedding.EmbeddingModel;
//import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
//import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
//import org.springframework.ai.vectorstore.SimpleVectorStore;
//import org.springframework.ai.vectorstore.VectorStore;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.context.annotation.Primary;
//import org.springframework.context.annotation.Profile;
//
/// **
// * 本地文件版向量库配置（SimpleVectorStore + JSON 文件持久化）。
// *
// * <p>默认激活（无 profile 时生效），通过 {@code --spring.profiles.active=pgvector} 切换到 PG 版。
// *
// * <p>首次启动读取 markdown 文档 embedding 后写入 {@code target/love-vector-store.json}，
// * 后续启动直接加载文件，跳过重新 embedding。
// */
//@Configuration
//@Profile("!pgvector")
//public class LocalVectorStoreRagConfig {
//
//    private static final String VECTOR_STORE_FILE = "target/love-vector-store.json";
//
//    @Resource
//    private EmbeddingModel embeddingModel;
//
//    @Bean
//    @Primary
//    public SimpleVectorStore loveVectorStore() {
//        return SimpleVectorStore.builder(embeddingModel).build();
//    }
//
//    @Bean
//    public RetrievalAugmentationAdvisor retrievalAugmentationAdvisor(VectorStore vectorStore) {
//        return RetrievalAugmentationAdvisor.builder()
//            .documentRetriever(VectorStoreDocumentRetriever.builder().vectorStore(vectorStore).topK(5).build()).build();
//    }
//
//    @Configuration
//    static class DataInitializer {
//
//        @Resource
//        private MyMarkdownReader myMarkdownReader;
//
//        @Resource
//        private SimpleVectorStore simpleVectorStore;
//
//        @PostConstruct
//        void init() {
//            File storeFile = new File(VECTOR_STORE_FILE);
//            if (storeFile.exists()) {
//                simpleVectorStore.load(storeFile);
//            } else {
//                simpleVectorStore.add(myMarkdownReader.loadMarkdown());
//                simpleVectorStore.save(storeFile);
//            }
//        }
//    }
//}