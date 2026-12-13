package com.aditya.ai_knowledge_assistant.dto;

// One source in the /ai/ask response: the JSON the frontend reads.
// id matches the [n] number in the prompt context and in the answer's citations.
// line = first line of the chunk (kept under this name so older clients still work);
// endLine = its last line, added with chunking (a chunk can span several lines).
public record SourceDto(int id, String file, int line, int endLine, String text, double score) {}
