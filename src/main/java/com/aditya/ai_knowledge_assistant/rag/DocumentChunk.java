package com.aditya.ai_knowledge_assistant.rag;

// One piece of a document, plus where it came from.
// A record: an immutable data class. Java generates the constructor, the final fields,
// the accessors text(), file() and line(), and equals/hashCode/toString.
// File and line travel with the text all the way to the API response, so the UI can show sources.
public record DocumentChunk(
        String text,   // the chunk content
        String file,   // source file name, e.g. "spring.txt"
        int line       // 1-based line number in that file, as shown in an editor
) {}
