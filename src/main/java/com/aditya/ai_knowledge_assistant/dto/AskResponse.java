package com.aditya.ai_knowledge_assistant.dto;

import java.util.List;

// Response of POST /ai/ask. A record now (was a class with only "answer").
// Jackson turns record components into JSON fields: {"answer": ..., "sources": [...], "matched": ...}
// matched = false means no document was relevant (the UI shows "Not in your documents").
public record AskResponse(String answer, List<SourceDto> sources, boolean matched) {}
