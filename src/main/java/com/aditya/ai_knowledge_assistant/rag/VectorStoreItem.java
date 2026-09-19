package com.aditya.ai_knowledge_assistant.rag;

import java.util.List;

public class VectorStoreItem {

    private final  String chunk;
    private  final List<Double> embedding;

    public VectorStoreItem(String chunk,List<Double> embedding){
        this.chunk=chunk;
        this.embedding=embedding;
    }

    public String getChunk() {
        return chunk;
    }

    public List<Double> getEmbedding() {
        return embedding;
    }
}
