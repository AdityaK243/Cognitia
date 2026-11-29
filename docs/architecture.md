# Cognitia — High-Level Design (current state)

> Status: describes the code as of commit `03f39ba` (Phase 1 baseline).
> Planned work is marked as such. See the project blueprint for the full roadmap.

## 1. What the system does

Cognitia answers natural-language questions using a small knowledge base of text documents.
It uses **Retrieval-Augmented Generation (RAG)**: at question time it finds the stored text
most similar in meaning to the question and gives that text to a language model as context.

Everything runs locally:

| Component | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4, Gradle |
| Embedding model | `nomic-embed-text` via Ollama (`/api/embeddings`) |
| Generation model | `mistral` via Ollama (`/api/generate`) |
| Vector store | In-memory `List<VectorStoreItem>` |
| Knowledge base | `src/main/resources/documents/*.txt` |

## 2. Component view

```mermaid
flowchart TB
    Client([Client / curl])

    subgraph App["Spring Boot app (port 8080)"]
        Controller["AIController<br/>POST /ai/ask"]
        AIService["AIService<br/>orchestration + prompt + Ollama call"]
        VSS["VectorStoreService<br/>in-memory store + cosine search"]
        Embed["EmbeddingService"]
        Loader["FileLoaderService<br/>load + line chunking"]
        Errors["GlobalExceptionHandler"]
    end

    Docs[("documents/*.txt")]
    subgraph Ollama["Ollama (localhost:11434)"]
        EmbAPI["/api/embeddings<br/>nomic-embed-text"]
        GenAPI["/api/generate<br/>mistral"]
    end

    Client --> Controller --> AIService
    AIService --> VSS
    AIService --> GenAPI
    VSS --> Embed --> EmbAPI
    VSS --> Loader --> Docs
```

## 3. Data flows

### 3.1 Ingestion (once, at startup)

`VectorStoreService.initialize()` runs via `@PostConstruct`:

1. `FileLoaderService.loadChunks()` reads every `documents/*.txt` file.
2. Each non-empty line becomes one chunk (27 chunks today, from 4 files).
3. For each chunk, `EmbeddingService` calls Ollama and gets a vector (one HTTP call per chunk).
4. The chunk and vector are stored together as a `VectorStoreItem` in memory.

The store is rebuilt on every restart. If Ollama is not running, the application fails to start.

### 3.2 Query (per request)

```mermaid
sequenceDiagram
    participant C as Client
    participant Ctl as AIController
    participant AI as AIService
    participant VS as VectorStoreService
    participant E as EmbeddingService
    participant O as Ollama

    C->>Ctl: POST /ai/ask {"question": "..."}
    Ctl->>AI: getAnswer(question)
    AI->>VS: search(question)
    VS->>E: getEmbedding(question)
    E->>O: /api/embeddings
    O-->>E: vector
    VS->>VS: cosine similarity vs every stored item (O(N×D))
    VS-->>AI: single best chunk
    AI->>AI: build prompt (context + question)
    AI->>O: /api/generate (stream=false)
    O-->>AI: {"response": "..."}
    AI-->>Ctl: answer text
    Ctl-->>C: {"answer": "..."}
```

## 4. Class responsibilities

| Class | Blueprint module | Responsibility |
|---|---|---|
| `AiKnowledgeAssistantApplication` | — | Spring Boot entry point |
| `AppConfig` | 2 | Provides the shared `RestTemplate` bean |
| `AIController` | 1 | HTTP endpoint `POST /ai/ask` |
| `AskRequest` / `AskResponse` | 1, 10 | Request and response DTOs |
| `GlobalExceptionHandler` | 1 | Intended JSON error responses (see limitations) |
| `AIService` | 2, 8, 9 | Orchestrates search, builds the prompt, calls Ollama generate |
| `FileLoaderService` | 3, 4 | Loads text files and splits them into line chunks |
| `EmbeddingService` | 5 | Calls Ollama embeddings API |
| `VectorStoreItem` | 6 | Chunk text + embedding |
| `VectorStoreService` | 6, 7 | In-memory store, cosine similarity, best-match search |
| `SimilarityResult` | 7 | Chunk + score; not used yet (prepared for Top-K) |

## 5. Configuration

`src/main/resources/application.properties`:

| Property | Value |
|---|---|
| `ollama.url` | `http://localhost:11434/api/generate` |
| `ollama.model` | `mistral` |
| `ollama.embedding.url` | `http://localhost:11434/api/embeddings` |
| `ollama.embedding.model` | `nomic-embed-text` |

Any property can be overridden at launch, e.g. `java -jar app.jar --ollama.model=llama3`.

## 5.1 Error responses

| Situation | Status | Handled by |
|---|---|---|
| Ollama embedding or generation fails | 503 | `AiServiceException` → `GlobalExceptionHandler` |
| Malformed JSON, wrong method, wrong content type | 400 / 405 / 415 | Spring defaults via `ResponseEntityExceptionHandler` |
| Any other unexpected error | 500 (details logged, not returned) | `GlobalExceptionHandler` |

## 6. Observed behaviour (Phase 1 test, 2026-11-29)

| Question | Best chunk (score) | Result | Latency |
|---|---|---|---|
| What is Docker? | "Docker is a containerization platform." (0.86) | Correct, grounded | 3 s |
| Explain how Dependency Injection works in Spring and why it is useful. | "Dependency Injection is a design pattern used heavily in Spring Framework." (0.89) | Long answer mostly **not** from the documents | 18 s |
| What is Kubernetes? | Docker chunk (0.55) | "I don't know" | 1 s |

The Dependency Injection case shows the main weakness: the knowledge base has three relevant
lines, but only one is retrieved, so the model fills the gap from its own knowledge despite the
"use ONLY the context" instruction. This question is the regression check for Phase 2.

## 7. Known limitations

**Retrieval quality**
- Only one chunk is retrieved (no Top-K).
- One line = one chunk; related sentences are split apart.
- No minimum similarity threshold; irrelevant chunks are still passed as context.
- Chunks do not record their source file, so citations are impossible.

**Robustness**
- `RestTemplate` has no timeouts.
- `cosineSimilarity` does not check vector length mismatches or zero vectors; an empty store returns `""`.
- No request validation (empty questions are sent to Ollama).

**Design**
- `FileLoaderService` mixes loading and chunking; `AIService` mixes orchestration, prompt building and the Ollama client (Single Responsibility).
- Services depend on concrete classes rather than interfaces, so the model provider or chunking strategy cannot be swapped without editing them.

**Fixed in the Phase 1 cleanup**
- `GlobalExceptionHandler` had no `@ExceptionHandler`, so it never ran. It now returns 503 for AI failures and 500 for unexpected errors.
- `AIService` threw away the original exception; it now keeps it as the cause.
- `FileLoaderService` used `Resource.getFile()`, which fails inside a jar; it now reads via `getInputStream()` (verified by running the jar).
- Embedding URL and model were hardcoded; they are now in `application.properties`.
- Full prompts were logged at INFO; now DEBUG. `System.out.println` calls replaced with the logger.
- Removed unused `testSearch()`, unused imports and the leftover root `data.txt`.

**Operations**
- Embeddings are recomputed on every startup, one HTTP call per chunk.
- The only test (`contextLoads`) needs a running Ollama instance.

## 8. Target direction (Phase 2, planned)

```mermaid
flowchart LR
    Loader["DocumentLoader"] --> Chunker["Chunker<br/>(size + overlap)"]
    Chunker --> Store["VectorStore<br/>chunk + source + embedding"]
    Q([Question]) --> Retriever["Retriever<br/>Top-K + threshold"]
    Store --> Retriever
    Retriever --> Ctx["ContextBuilder"]
    Ctx --> LLM["LlmClient (interface)<br/>OllamaLlmClient"]
    LLM --> Resp["AskResponse<br/>answer + sources"]
```

Phase 2 goals: Top-K retrieval using `SimilarityResult`, paragraph-sized chunks with overlap,
source metadata on each chunk, a similarity threshold, and a dedicated context builder.
