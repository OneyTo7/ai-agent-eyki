# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this
repository.

## Build & Test Commands

- **Build (skip tests):** `./mvnw package -DskipTests`
- **Build with tests:** `./mvnw clean package`
- **Run all tests:** `./mvnw test`
- **Run a single test class:** `./mvnw test -Dtest=AiInvestmentAdviserApplicationTests`
- **Run a single test method:**
  `./mvnw test -Dtest=AiInvestmentAdviserApplicationTests#doChatWithRag`
- **Compile:** `./mvnw compile`
- **Java version:** 21 (set `JAVA_HOME` to a JDK 21+)

## Prerequisites

- **PostgreSQL** with pgvector extension running locally at `localhost:5432`
- Database `ai_investment_adviser` must exist (auto-creates tables via `CREATE TABLE IF NOT EXISTS`)
- **DeepSeek API key** configured in `application.yml` (`spring.ai.deepseek.api-key`)
- ONNX embedding model (~90MB) auto-downloads to `~/.cache/spring-ai-transformers` on first run

## Architecture

Spring Boot 4.1.1 + Spring AI 2.0.1 application. An AI love-relationship advice agent ("Alex") using
DeepSeek as the LLM and PostgreSQL/pgvector for RAG.

### Key Packages

```
com.eyki.aiinvestmentadviser
├── AiInvestmentAdviserApplication.java   # Spring Boot entry point
├── app/
│   └── AiLoveAgent.java                  # Core agent: ChatClient with advisor chain
├── advisor/
│   ├── SafeValidAdvisor.java             # Input/output safety: sensitive words, injection, PII
│   ├── ReReadingAdvisor.java             # Re2 pattern: repeats user question before answering
│   └── MyLogAdvisor.java                 # Token usage logging
├── memory/
│   ├── PgChatMemoryRepository.java       # Active: PostgreSQL JSONB-backed chat memory
│   └── FileChatMemoryRepository.java     # Legacy: file-based (commented out)
├── store/
│   ├── PgVectorStoreConfig.java          # Active: PGVector + RAG advisor + auto-init
│   └── LocalVectorStoreConfig.java       # Legacy: SimpleVectorStore (commented out)
├── etl/
│   └── MyMarkdownReader.java            # Reads `resources/document/*.md` into AI Documents
└── dto/
    └── TextReportDto.java               # title, type, content record
```

### Advisor Chain Order

1. **SafeValidAdvisor** (HIGHEST_PRECEDENCE) — Input safety check before model call
2. **ReReadingAdvisor** (HIGHEST_PRECEDENCE + 100) — Re2: appends "Read the question again: ..." to
   user message
3. **MessageChatMemoryAdvisor** (HIGHEST_PRECEDENCE + 200) — Injects conversation history
4. **MyLogAdvisor** (order=500) — Logs token usage after call
5. **RetrievalAugmentationAdvisor** (RAG) — Added per-method via `doChatWithRag()`

### AiLoveAgent API

- `doChat(message, conversationId)` — Basic chat with memory
- `doChatWithReport(message, conversationId)` — Returns structured `TextReportDto`
- `doChatWithRag(message, conversationId)` — Chat with RAG from markdown knowledge base

### RAG Knowledge Base

- Documents: `src/main/resources/document/` — Chinese relationship advice markdown files (单身篇,
  恋爱篇, 已婚篇)
- Embedding: Local ONNX transformer (384-dim), auto-downloaded on first run
- Vector store: PostgreSQL pgvector table `love_docs`, HNSW index, cosine distance
- Auto-initialization: On first start, if vector store is empty, reads markdown → embeds → stores

### Key Dependencies

- Spring AI DeepSeek starter (chat)
- Spring AI Markdown Document Reader
- Spring AI RAG
- Spring AI pgvector starter
- Spring AI transformer starter (embedding)
- PostgreSQL JDBC driver
- Lombok