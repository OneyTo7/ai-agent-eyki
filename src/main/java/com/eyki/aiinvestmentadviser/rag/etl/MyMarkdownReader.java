package com.eyki.aiinvestmentadviser.rag.etl;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * 读取 {@code resources/document} 下所有 Markdown 恋爱知识文档。 {@code @Value("classpath:document/*.md")} 注入 Resource 数组(会展开通配符),
 * 每个文件单独构建 reader,并把文件名写入该文件所有 Document 的 {@code filename} 元数据。
 */
@Component
public class MyMarkdownReader {

    private final Resource[] resources;

    MyMarkdownReader(@Value("classpath:document/*.md") Resource[] resources) {
        this.resources = resources;
    }

    public List<Document> loadMarkdown() {
        List<Document> documents = new ArrayList<>();
        for (Resource resource : this.resources) {
            String filename = resource.getFilename();
            String status = filename.substring(filename.length() - 6, filename.length() - 4);
            MarkdownDocumentReaderConfig config =
                MarkdownDocumentReaderConfig.builder().withHorizontalRuleCreateDocument(true)
                    .withIncludeCodeBlock(false).withIncludeBlockquote(false)
                    .withAdditionalMetadata("filename", resource.getFilename()).withAdditionalMetadata("status", status)
                    .build();
            documents.addAll(new MarkdownDocumentReader(resource, config).get());
        }
        return documents;
    }
}
