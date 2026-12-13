package com.aditya.ai_knowledge_assistant.rag;

// One piece of a document, plus where it came from.
// A record: an immutable data class. Java generates the constructor, the final fields,
// the accessors text(), file(), startLine() and endLine(), and equals/hashCode/toString.
// File and lines travel with the text all the way to the API response, so the UI can show sources.
public record DocumentChunk(
        String text,      // the chunk content (one or more whole sentences)
        String file,      // source file name, e.g. "spring.txt"
        int startLine,    // 1-based line where the chunk starts, as shown in an editor
        int endLine       // 1-based line where it ends (same as startLine for a one-line chunk)
) {}
