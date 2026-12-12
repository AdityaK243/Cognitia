package com.aditya.ai_knowledge_assistant.service;

import com.aditya.ai_knowledge_assistant.exception.AiServiceException;
import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;

import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AIService {

    private final RestTemplate restTemplate;
    private final VectorStoreService vectorStoreService;

    public AIService(RestTemplate restTemplate, VectorStoreService vectorStoreService) {
        this.restTemplate = restTemplate;
        this.vectorStoreService = vectorStoreService;

    }

    private static final Logger log = LoggerFactory.getLogger(AIService.class);

    @Value("${ollama.url}")
    private String ollamaUrl;

    @Value("${ollama.model}")
    private String model;

    public String getAnswer(String question) {
        try {
            String url = ollamaUrl;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            //String context = vectorStoreService.search(question);
            // search() now returns the top-K relevant chunks (best first), not one String.
            List<SimilarityResult> results = vectorStoreService.search(question);

            // Nothing passed the similarity threshold, so our documents can't answer this.
            // Answer directly and skip the Ollama call: faster, and the model can't make things up.
            if (results.isEmpty()) {
                log.info("No relevant context found, skipping the model call");
                return "I don't know";
            }

            // Number each chunk: [1] ..., [2] ...
            // This makes the context easy to read in the logs and lets us show sources later.
            StringBuilder contextBuilder = new StringBuilder();
            for (int i = 0; i < results.size(); i++) {
                contextBuilder.append("[").append(i + 1).append("] ")
                        .append(results.get(i).getChunk())
                        .append("\n");
            }
            String context = contextBuilder.toString();

            String fullPrompt = """
                    You are an AI assistant.
                    
                    Use ONLY the provided context to answer the question.
                    If the answer is not in the context, say "I don't know".
                    
                    Context:
                    %s
                    
                    Question:
                    %s
                    
                    Answer:
                    """.formatted(context, question);

            // DEBUG, not INFO: the prompt contains document text, which may be private once users
            // upload their own files. Enable with logging.level...AIService=DEBUG when debugging prompts.
            log.debug("FINAL PROMPT: {}", fullPrompt);

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", model);
            requestBody.put("prompt", fullPrompt);
            requestBody.put("stream", false);

            ObjectMapper mapper = new ObjectMapper();
            String body = mapper.writeValueAsString(requestBody);

            HttpEntity<String> entity = new HttpEntity<>(body, headers);

            log.info("Calling Ollama API with question: {}", question);

            ResponseEntity<String> response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    String.class
            );

            log.info("Received response from Ollama");

            JsonNode jn = mapper.readTree(response.getBody());

            return jn.get("response").asText();
        } catch (Exception e) {
            // Keep the original exception as the cause so the real reason is not lost.
            throw new AiServiceException("Failed to get an answer: " + e.getMessage(), e);
        }
    }

}
