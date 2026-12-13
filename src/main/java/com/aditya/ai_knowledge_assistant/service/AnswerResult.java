package com.aditya.ai_knowledge_assistant.service;

import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;

import java.util.List;

// What AIService produces: the answer text plus the chunks it was based on.
// Internal (service layer) data; the controller turns it into the JSON shape (AskResponse).
// An empty sources list means nothing passed the similarity threshold.
public record AnswerResult(String answer, List<SimilarityResult> sources) {}
