package com.aditya.ai_knowledge_assistant.rag;

public class SimilarityResult {

    private final String chunk;
    private final double score;

    public SimilarityResult(String chunk, double score) {
        this.chunk = chunk;
        this.score = score;
    }

    public String getChunk() {
        return chunk;
    }

    public double getScore() {
        return score;
    }
}
