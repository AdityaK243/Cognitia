package com.aditya.ai_knowledge_assistant.rag;

import java.util.List;

public class VectorStoreItem {

    // The chunk with its source metadata (was String: text only).
    private final DocumentChunk chunk;
    private final List<Double> embedding;

    public VectorStoreItem(DocumentChunk chunk, List<Double> embedding) {
        this.chunk = chunk;
        this.embedding = embedding;
    }

    public DocumentChunk getChunk() {
        return chunk;
    }

    public List<Double> getEmbedding() {
        return embedding;
    }
}
