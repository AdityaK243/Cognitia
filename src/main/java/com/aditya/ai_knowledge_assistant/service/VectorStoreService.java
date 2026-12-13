package com.aditya.ai_knowledge_assistant.service;

import com.aditya.ai_knowledge_assistant.rag.DocumentChunk;
import com.aditya.ai_knowledge_assistant.rag.FileLoaderService;
import com.aditya.ai_knowledge_assistant.rag.VectorStoreItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;   // the chunk + score pair we return
import java.util.Comparator;                                       // tells the heap how to order items
import java.util.PriorityQueue;                                    // Java's min-heap

@Service
public class VectorStoreService {

    // Orders results by score, lowest first. PriorityQueue uses it to keep the
    // weakest result on top (a min-heap), and we reverse it for the final best-first list.
    private static final Comparator<SimilarityResult> BY_SCORE =
            Comparator.comparingDouble(SimilarityResult::getScore);
    private static final Logger log = LoggerFactory.getLogger(VectorStoreService.class);

//    // How many top chunks search() returns (see rag.top-k in application.properties).
//    @Value("${rag.top-k}")
//    private int topK;
//
//    // Minimum cosine similarity for a chunk to count as relevant (rag.min-score).
//    @Value("${rag.min-score}")
//    private double minScore;

    // How many top chunks search() returns (see rag.top-k in application.properties).
    // Set through the constructor (not @Value on the field), so it can be final
    // and a unit test can pass its own value without Spring.
    private final int topK;

    // Minimum cosine similarity for a chunk to count as relevant (rag.min-score).
    private final double minScore;

    private final FileLoaderService fileLoaderService;

    private final EmbeddingService embeddingService;

    private final List<VectorStoreItem> vectorStore =
            new ArrayList<>();

    // Constructor injection: Spring calls this and fills every parameter.
    // The two services are beans. The two numbers come from application.properties through @Value.
    // In a unit test we call it ourselves: new VectorStoreService(fakeLoader, fakeEmbeddings, 3, 0.65).
    public VectorStoreService(
            FileLoaderService fileLoaderService,
            EmbeddingService embeddingService,
            @Value("${rag.top-k}") int topK,
            @Value("${rag.min-score}") double minScore) {

        this.fileLoaderService = fileLoaderService;
        this.embeddingService = embeddingService;
        this.topK = topK;
        this.minScore = minScore;
    }

    @PostConstruct
    public void initialize() throws Exception {

        // Chunks now carry their source file and line (was List<String>).
        List<DocumentChunk> chunks = fileLoaderService.loadChunks();


        for(DocumentChunk chunk : chunks) {
            // Embed only the text; file and line are metadata, not meaning.
            List<Double> embedding = embeddingService.getEmbedding(chunk.text());

            VectorStoreItem  vectorStoreItem = new VectorStoreItem(chunk, embedding);
            vectorStore.add(vectorStoreItem);
        }


    }

//    public String search(String question) throws Exception {
//
//        List<Double> questionEmbedding =
//                embeddingService.getEmbedding(question);
//
//        double bestScore = -1;
//        String bestChunk = "";
//
//        for (VectorStoreItem item : vectorStore) {
//
//            double similarity =
//                    cosineSimilarity(
//                            questionEmbedding,
//                            item.getEmbedding()
//                    );
//
//            if (similarity > bestScore) {
//                bestScore = similarity;
//                bestChunk = item.getChunk();
//            }
//        }
//
//        // Logged at INFO for now so we can watch retrieval scores while tuning Phase 2
//        // (e.g. to pick a similarity threshold). Move to DEBUG once retrieval is stable.
//        log.info("Best match (score={}): {}", bestScore, bestChunk);
//
//        return bestChunk;
//    }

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


    // Returns the top-K chunks most similar to the question, best first.
    // Chunks scoring below minScore are left out, so the list can be EMPTY,
    // which means "nothing in our documents is relevant".
    // Changed from returning one String (only the single best chunk).
    public List<SimilarityResult> search(String question) throws Exception {

        List<Double> questionEmbedding = embeddingService.getEmbedding(question);

        // Min-heap holding at most topK results. peek() always gives the WEAKEST one we kept,
        // which is the score a new chunk has to beat. Memory stays O(K), not O(N).
        PriorityQueue<SimilarityResult> heap = new PriorityQueue<>(BY_SCORE);

        for (VectorStoreItem item : vectorStore) {

            double score = cosineSimilarity(questionEmbedding, item.getEmbedding());

            // Rule 1: below the threshold means not relevant, so never keep it.
            if (score < minScore) {
                continue;
            }

            if (heap.size() < topK) {
                // Rule 2: the heap isn't full yet, so keep it.
                heap.offer(new SimilarityResult(item.getChunk(), score));
            } else if (score > heap.peek().getScore()) {
                // Rule 3: full, but this beats our weakest. Remove the weakest and add this one.
                heap.poll();
                heap.offer(new SimilarityResult(item.getChunk(), score));
            }
            // Otherwise: not better than any of our K, so skip it.
        }

        // The heap only guarantees "smallest on top", not full order.
        // Copy the K items out and sort them best-first (cheap, since K is small).
        List<SimilarityResult> results = new ArrayList<>(heap);
        results.sort(BY_SCORE.reversed());

        // INFO while tuning Phase 2, so we can see which chunks were picked and their scores.
        if (results.isEmpty()) {
            log.info("No chunk scored above {} for: {}", minScore, question);
        }
        for (SimilarityResult r : results) {
            // Log file and line range too, now that each chunk knows where it came from.
            log.info("Match (score={}): {} lines {}-{}: {}", r.getScore(), r.getChunk().file(),
                    r.getChunk().startLine(), r.getChunk().endLine(), r.getChunk().text());
        }

        return results;
    }

    // Scores EVERY chunk against the question and returns them all, best first.
    // No Top-K and no threshold: used by the retrieval eval, which replays different
    // thresholds on the same scores. Normal question answering uses search() instead.
    // Cost: O(N log N) for the sort, fine for an offline measurement.
    public List<SimilarityResult> rankAll(String question) throws Exception {

        List<Double> questionEmbedding = embeddingService.getEmbedding(question);

        List<SimilarityResult> results = new ArrayList<>();
        for (VectorStoreItem item : vectorStore) {
            double score = cosineSimilarity(questionEmbedding, item.getEmbedding());
            results.add(new SimilarityResult(item.getChunk(), score));
        }
        results.sort(BY_SCORE.reversed());
        return results;
    }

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
