package com.aditya.ai_knowledge_assistant.rag;

import java.util.List;

// Splits one document's text into chunks for embedding.
//
// An interface (Strategy pattern): how we chunk is a choice we'll want to change
// (e.g. a token-based or PDF-page-aware chunker in Phase 3). A new strategy is a new
// class implementing this; FileLoaderService and everything after it stay unchanged
// (Open/Closed principle).
public interface Chunker {

    /**
     * @param file    the source file name, stored on every chunk (e.g. "spring.txt")
     * @param content the whole file's text
     * @return the chunks in document order; empty if the text has no content
     */
    List<DocumentChunk> chunk(String file, String content);
}
