package com.eyki.aiinvestmentadviser.etl;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eyki.aiinvestmentadviser.rag.etl.MyMarkdownReader;
import jakarta.annotation.Resource;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class MyMarkdownReaderTest {
    @Resource
    private MyMarkdownReader myMarkdownReader;

    @Test
    void loadMarkdown() {
        List<Document> documents = myMarkdownReader.loadMarkdown();
        assertNotNull(documents);
        assertTrue(!documents.isEmpty());
    }
}