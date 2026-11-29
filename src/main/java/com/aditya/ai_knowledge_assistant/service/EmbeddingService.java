package com.aditya.ai_knowledge_assistant.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class EmbeddingService {

    private final RestTemplate restTemplate;

    // Read from application.properties so the URL can change per environment
    // (e.g. Docker) without recompiling.
    @Value("${ollama.embedding.url}")
    private String embeddingUrl;

    // Must be the same model for documents and questions: vectors from
    // different models cannot be compared.
    @Value("${ollama.embedding.model}")
    private String embeddingModel;

    public EmbeddingService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public List<Double> getEmbedding(String text) throws Exception {

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> bodyMap = Map.of(
                "model", embeddingModel,
                "prompt", text
        );

        ObjectMapper mapper = new ObjectMapper();

        String body = mapper.writeValueAsString(bodyMap);

        HttpEntity<String> entity = new HttpEntity<>(body, headers);

        ResponseEntity<String> response = restTemplate.exchange(
                embeddingUrl,
                HttpMethod.POST,
                entity,
                String.class
        );

        JsonNode jsonNode = mapper.readTree(response.getBody());

        JsonNode embeddingArray = jsonNode.get("embedding");

        List<Double> embedding = new ArrayList<>();

        for (JsonNode value : embeddingArray) {
            embedding.add(value.asDouble());
        }

        return embedding;
    }
}