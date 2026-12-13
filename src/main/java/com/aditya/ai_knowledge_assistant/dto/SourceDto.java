package com.aditya.ai_knowledge_assistant.dto;

// One source in the /ai/ask response: the JSON the frontend reads.
// id matches the [n] number in the prompt context and in the answer's citations.
public record SourceDto(int id, String file, int line, String text, double score) {}
