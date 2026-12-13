package com.aditya.ai_knowledge_assistant.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Chunking with overlap: a sliding window of whole sentences.
//
//   sentences: [s1] [s2] [s3] [s4] [s5] [s6] [s7]
//   chunk A:   [s1  s2  s3  s4]
//   chunk B:               [s4  s5  s6  s7]      <- s4 is in both: the overlap
//
// - Sentences are added to a chunk while it stays within maxChars.
// - A sentence is never cut: one longer than maxChars becomes a chunk on its own.
// - Each new chunk starts by repeating the last `overlapSentences` sentences of the
//   previous one, so an idea on the border between two chunks is never split in half.
@Component
public class SentenceWindowChunker implements Chunker {

    // One sentence and the line it was found on.
    private record Sentence(String text, int line) {}

    private final int maxChars;
    private final int overlapSentences;

    // Settings come from application.properties (rag.chunk.*). Constructor injection,
    // so a unit test can create a chunker with its own values and no Spring.
    public SentenceWindowChunker(
            @Value("${rag.chunk.max-chars}") int maxChars,
            @Value("${rag.chunk.overlap-sentences}") int overlapSentences) {

        // Fail at startup with a clear message instead of producing strange chunks later.
        if (maxChars <= 0) {
            throw new IllegalArgumentException("rag.chunk.max-chars must be > 0, was " + maxChars);
        }
        if (overlapSentences < 0) {
            throw new IllegalArgumentException("rag.chunk.overlap-sentences must be >= 0, was " + overlapSentences);
        }
        this.maxChars = maxChars;
        this.overlapSentences = overlapSentences;
    }

    @Override
    public List<DocumentChunk> chunk(String file, String content) {
        List<Sentence> sentences = splitIntoSentences(content);
        List<DocumentChunk> chunks = new ArrayList<>();

        int start = 0; // index of the first sentence of the current chunk
        while (start < sentences.size()) {

            // Grow the window [start..end] while the next sentence still fits.
            int end = start;
            int length = sentences.get(start).text().length();
            while (end + 1 < sentences.size()
                    && length + 1 + sentences.get(end + 1).text().length() <= maxChars) { // +1 = joining space
                end++;
                length += 1 + sentences.get(end).text().length();
            }

            chunks.add(toChunk(file, sentences.subList(start, end + 1)));

            if (end == sentences.size() - 1) {
                break; // the last sentence is in a chunk: done
            }

            // Next window starts `overlapSentences` sentences before the end of this one.
            int next = end + 1 - overlapSentences;
            // Always move forward by at least one sentence. Without this, an overlap as big
            // as the window (e.g. a single long sentence) would repeat the same chunk forever.
            start = Math.max(next, start + 1);
        }
        return chunks;
    }

    // Joins the window's sentences into one chunk, keeping the first and last line numbers.
    private DocumentChunk toChunk(String file, List<Sentence> window) {
        StringBuilder text = new StringBuilder();
        for (Sentence s : window) {
            if (!text.isEmpty()) {
                text.append(' ');
            }
            text.append(s.text());
        }
        int startLine = window.get(0).line();
        int endLine = window.get(window.size() - 1).line();
        return new DocumentChunk(text.toString(), file, startLine, endLine);
    }

    // Splits the text into sentences, remembering each sentence's line number.
    // BreakIterator is the JDK's built-in sentence finder: it knows where sentences end
    // better than splitting on "." (e.g. it keeps "3.5" together).
    private List<Sentence> splitIntoSentences(String content) {
        List<Sentence> sentences = new ArrayList<>();
        // \R matches any line break (\n, \r\n), so Windows-edited files split correctly.
        String[] lines = content.split("\\R");

        BreakIterator iterator = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int lineNumber = i + 1; // editors count lines from 1; blank lines still count

            iterator.setText(line);
            int from = iterator.first();
            for (int to = iterator.next(); to != BreakIterator.DONE; from = to, to = iterator.next()) {
                String sentence = line.substring(from, to).trim();
                if (!sentence.isEmpty()) {
                    sentences.add(new Sentence(sentence, lineNumber));
                }
            }
        }
        return sentences;
    }
}
