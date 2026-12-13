package com.aditya.ai_knowledge_assistant.rag;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Unit tests for chunking with overlap. Pure logic (text in, chunks out): no Spring, no mocks.
class SentenceWindowChunkerTest {

    // Three short sentences on separate lines, with blank lines between (like the sample files).
    // Lengths: 19, 20 and 19 characters.
    private static final String THREE_SENTENCES = """
            Alpha is the first.

            Bravo is the second.

            Charlie is the 3rd.
            """;

    @Test
    void groupsSentencesUpToMaxChars() {
        // 45 chars fits two sentences plus the joining space (40), not all three (60).
        Chunker chunker = new SentenceWindowChunker(45, 0);

        List<DocumentChunk> chunks = chunker.chunk("test.txt", THREE_SENTENCES);

        assertThat(chunks).extracting(DocumentChunk::text)
                .containsExactly("Alpha is the first. Bravo is the second.", "Charlie is the 3rd.");
    }

    @Test
    void neighbouringChunksShareTheOverlapSentence() {
        Chunker chunker = new SentenceWindowChunker(45, 1);

        List<DocumentChunk> chunks = chunker.chunk("test.txt", THREE_SENTENCES);

        // "Bravo" ends chunk 1 and starts chunk 2: that's the overlap.
        assertThat(chunks).extracting(DocumentChunk::text)
                .containsExactly("Alpha is the first. Bravo is the second.",
                        "Bravo is the second. Charlie is the 3rd.");
    }

    @Test
    void recordsFileAndLineRange() {
        Chunker chunker = new SentenceWindowChunker(45, 1);

        List<DocumentChunk> chunks = chunker.chunk("test.txt", THREE_SENTENCES);

        // Blank lines count, so the sentences are on lines 1, 3 and 5.
        assertThat(chunks.get(0).file()).isEqualTo("test.txt");
        assertThat(chunks.get(0).startLine()).isEqualTo(1);
        assertThat(chunks.get(0).endLine()).isEqualTo(3);
        assertThat(chunks.get(1).startLine()).isEqualTo(3);
        assertThat(chunks.get(1).endLine()).isEqualTo(5);
    }

    @Test
    void neverCutsASentenceLongerThanMaxChars() {
        String longSentence = "This single sentence is clearly longer than the tiny limit we set.";
        Chunker chunker = new SentenceWindowChunker(20, 1);

        List<DocumentChunk> chunks = chunker.chunk("test.txt", longSentence + "\nShort one.");

        // The long sentence stays whole as its own chunk; the next chunk still moves forward.
        assertThat(chunks).extracting(DocumentChunk::text)
                .containsExactly(longSentence, "Short one.");
    }

    @Test
    void splitsSeveralSentencesOnOneLine() {
        // PDFs often have many sentences per line; each must be found, all on line 1.
        Chunker chunker = new SentenceWindowChunker(20, 0);

        List<DocumentChunk> chunks = chunker.chunk("test.txt", "One is here. Two is here. Three is here.");

        assertThat(chunks).extracting(DocumentChunk::text)
                .containsExactly("One is here.", "Two is here.", "Three is here.");
        assertThat(chunks).allSatisfy(c -> assertThat(c.startLine()).isEqualTo(1));
    }

    @Test
    void emptyTextGivesNoChunks() {
        Chunker chunker = new SentenceWindowChunker(300, 1);

        assertThat(chunker.chunk("empty.txt", "")).isEmpty();
        assertThat(chunker.chunk("blank.txt", "\n   \n\n")).isEmpty();
    }

    @Test
    void chunksStayWithinMaxCharsOnARealDocument() throws Exception {
        Chunker chunker = new SentenceWindowChunker(300, 1);

        List<DocumentChunk> chunks = chunker.chunk("spring.txt", readDocument("spring.txt"));

        // Every chunk fits the limit (no sentence in spring.txt is longer than 300 chars).
        assertThat(chunks).allSatisfy(c -> assertThat(c.text().length()).isLessThanOrEqualTo(300));
        // The three Dependency Injection sentences (lines 7, 9, 11) land together in one chunk:
        // the whole point of chunking for the DI question.
        assertThat(chunks).anySatisfy(c -> {
            assertThat(c.startLine()).isEqualTo(7);
            assertThat(c.endLine()).isEqualTo(11);
        });
    }

    @Test
    void rejectsInvalidSettings() {
        assertThatThrownBy(() -> new SentenceWindowChunker(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SentenceWindowChunker(300, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Reads one of the real sample documents from src/main/resources/documents.
    private static String readDocument(String name) throws Exception {
        try (InputStream in = SentenceWindowChunkerTest.class.getResourceAsStream("/documents/" + name)) {
            assertThat(in).as("document %s on the classpath", name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
