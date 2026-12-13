package com.aditya.ai_knowledge_assistant.service;

import com.aditya.ai_knowledge_assistant.rag.DocumentChunk;
import com.aditya.ai_knowledge_assistant.rag.FileLoaderService;
import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;   // readable checks: assertThat(x).isEqualTo(y)
import static org.mockito.Mockito.mock;                     // creates a fake object
import static org.mockito.Mockito.when;                     // sets what the fake returns

// Unit test for the Top-K search. No Spring and no Ollama: every dependency is a fake,
// so the test runs in milliseconds and gives the same result every time.
class VectorStoreServiceTest {

    private FileLoaderService fileLoader;
    private EmbeddingService embeddings;

    // Runs before EACH test, so every test starts with fresh fakes.
    @BeforeEach
    void setUp() throws Exception {
        fileLoader = mock(FileLoaderService.class);
        embeddings = mock(EmbeddingService.class);

        // The question points straight along the x-axis.
        when(embeddings.getEmbedding("question")).thenReturn(List.of(1.0, 0.0));

        // Fake chunk vectors, chosen so the cosine score with [1, 0] is easy to predict:
        when(embeddings.getEmbedding("exact")).thenReturn(List.of(1.0, 0.0));     // 1.00
        when(embeddings.getEmbedding("close")).thenReturn(List.of(0.9, 0.1));     // ~0.99
        when(embeddings.getEmbedding("medium")).thenReturn(List.of(0.7, 0.3));    // ~0.92
        when(embeddings.getEmbedding("weak")).thenReturn(List.of(0.5, 0.5));      // ~0.71
        when(embeddings.getEmbedding("unrelated")).thenReturn(List.of(0.0, 1.0)); // 0.00
    }

    // Builds a store holding the given chunks. Called with our own topK and minScore,
    // which is only possible because of constructor injection.
    private VectorStoreService createStore(int topK, double minScore, List<String> chunks) throws Exception {
        // Wrap each name as a chunk from a fake file; start and end line = position + 1.
        // The text is still the name, so the embedding stubs in setUp() keep working.
        List<DocumentChunk> docChunks = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            docChunks.add(new DocumentChunk(chunks.get(i), "test.txt", i + 1, i + 1)); // one-line chunks
        }
        when(fileLoader.loadChunks()).thenReturn(docChunks);
        VectorStoreService store = new VectorStoreService(fileLoader, embeddings, topK, minScore);
        store.initialize();   // no Spring here, so we call the @PostConstruct method ourselves
        return store;
    }

    @Test
    void returnsTopKBestFirst() throws Exception {
        // Chunks are in a mixed order on purpose: the result must be sorted by score,
        // not just returned in the order the chunks were loaded.
        VectorStoreService store = createStore(3, 0.65,
                List.of("weak", "medium", "unrelated", "exact", "close"));

        List<SimilarityResult> results = store.search("question");

        // Only K = 3 results, the three highest, best first.
        assertThat(results).extracting(r -> r.getChunk().text())
                .containsExactly("exact", "close", "medium");
    }

    @Test
    void dropsChunksBelowMinScore() throws Exception {
        // K = 10 is bigger than the number of chunks, so ONLY the threshold can remove anything.
        VectorStoreService store = createStore(10, 0.65,
                List.of("weak", "medium", "unrelated", "exact", "close"));

        List<SimilarityResult> results = store.search("question");

        // 4 chunks pass 0.65. "unrelated" (0.00) must be gone.
        assertThat(results).hasSize(4);
        assertThat(results).extracting(r -> r.getChunk().text())
                .doesNotContain("unrelated");
        // Every score kept is at or above the threshold.
        assertThat(results).allSatisfy(r -> assertThat(r.getScore()).isGreaterThanOrEqualTo(0.65));
    }

    @Test
    void returnsEmptyListWhenNothingIsRelevant() throws Exception {
        // The only chunk scores 0.00, below 0.65.
        VectorStoreService store = createStore(3, 0.65, List.of("unrelated"));

        List<SimilarityResult> results = store.search("question");

        // Empty means "no relevant context", and AIService answers "I don't know" without calling Ollama.
        assertThat(results).isEmpty();
    }

    @Test
    void keepsFileAndLineOfEachChunk() throws Exception {
        // "exact" is 4th in the list, so createStore gives it line 4.
        VectorStoreService store = createStore(3, 0.65,
                List.of("weak", "medium", "unrelated", "exact", "close"));

        SimilarityResult best = store.search("question").get(0);

        // The best match must still know where it came from.
        assertThat(best.getChunk().text()).isEqualTo("exact");
        assertThat(best.getChunk().file()).isEqualTo("test.txt");
        assertThat(best.getChunk().startLine()).isEqualTo(4);
        assertThat(best.getChunk().endLine()).isEqualTo(4);
    }
}
