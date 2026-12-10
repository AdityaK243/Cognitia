package com.aditya.ai_knowledge_assistant.service;

import com.aditya.ai_knowledge_assistant.rag.FileLoaderService;
import com.aditya.ai_knowledge_assistant.rag.VectorStoreItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;

@Service
public class VectorStoreService {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreService.class);

    // How many top chunks search() returns (see rag.top-k in application.properties).
    @Value("${rag.top-k}")
    private int topK;

    // Minimum cosine similarity for a chunk to count as relevant (rag.min-score).
    @Value("${rag.min-score}")
    private double minScore;

    private final FileLoaderService fileLoaderService;

    private final EmbeddingService embeddingService;

    private final List<VectorStoreItem> vectorStore =
            new ArrayList<>();

    public VectorStoreService(
            FileLoaderService fileLoaderService,
            EmbeddingService embeddingService) {

        this.fileLoaderService = fileLoaderService;
        this.embeddingService = embeddingService;
    }
    @PostConstruct
    public void initialize() throws Exception {

        List<String> chunks = fileLoaderService.loadChunks();


        for(String chunk : chunks) {
            List<Double> embedding = embeddingService.getEmbedding(chunk);

            VectorStoreItem  vectorStoreItem = new VectorStoreItem(chunk, embedding);
            vectorStore.add(vectorStoreItem);
        }


    }

    public String search(String question) throws Exception {

        List<Double> questionEmbedding =
                embeddingService.getEmbedding(question);

        double bestScore = -1;
        String bestChunk = "";

        for (VectorStoreItem item : vectorStore) {

            double similarity =
                    cosineSimilarity(
                            questionEmbedding,
                            item.getEmbedding()
                    );

            if (similarity > bestScore) {
                bestScore = similarity;
                bestChunk = item.getChunk();
            }
        }

        // Logged at INFO for now so we can watch retrieval scores while tuning Phase 2
        // (e.g. to pick a similarity threshold). Move to DEBUG once retrieval is stable.
        log.info("Best match (score={}): {}", bestScore, bestChunk);

        return bestChunk;
    }

//    private double cosineSimilarity(
//            List<Double> v1,
//            List<Double> v2) {
//
//        double dotProduct = 0.0;
//        double norm1 = 0.0;
//        double norm2 = 0.0;
//
//        for (int i = 0; i < v1.size(); i++) {
//
//            dotProduct += v1.get(i) * v2.get(i);
//
//            norm1 += Math.pow(v1.get(i), 2);
//
//            norm2 += Math.pow(v2.get(i), 2);
//        }
//
//        return dotProduct /
//                (Math.sqrt(norm1) * Math.sqrt(norm2));
//    }

    // Cosine similarity = (A · B) / (|A| × |B|).
    // Returns a score from -1 to 1: higher means the two texts are closer in meaning.
    private double cosineSimilarity(List<Double> v1, List<Double> v2) {

        // Vectors of different lengths come from different embedding models (or a broken
        // response). Their score would be meaningless, so fail loudly instead of guessing.
        if (v1.size() != v2.size()) {
            throw new IllegalArgumentException(
                    "Vector size mismatch: " + v1.size() + " vs " + v2.size());
        }

        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;

        for (int i = 0; i < v1.size(); i++) {
            // Read each value once, instead of calling get(i) three times.
            double a = v1.get(i);
            double b = v2.get(i);

            dotProduct += a * b;
            // a * a gives the same result as Math.pow(a, 2) but is simpler and faster.
            norm1 += a * a;
            norm2 += b * b;
        }

        // An all-zero vector has length 0, and dividing by 0 would give NaN,
        // which breaks every comparison. Treat it as "not similar to anything".
        if (norm1 == 0.0 || norm2 == 0.0) {
            return 0.0;
        }

        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }


}
