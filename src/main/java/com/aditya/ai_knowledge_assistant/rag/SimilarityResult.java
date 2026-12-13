package com.aditya.ai_knowledge_assistant.rag;

public class SimilarityResult {

    // The matched chunk with its source metadata (was String: text only).
    private final DocumentChunk chunk;
    private final double score;

    public SimilarityResult(DocumentChunk chunk, double score) {
        this.chunk = chunk;
        this.score = score;
    }

    public DocumentChunk getChunk() {
        return chunk;
    }

    public double getScore() {
        return score;
    }
}
