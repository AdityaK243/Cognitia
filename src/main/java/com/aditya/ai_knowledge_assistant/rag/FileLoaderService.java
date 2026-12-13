package com.aditya.ai_knowledge_assistant.rag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Service
public class FileLoaderService {

    private static final Logger log = LoggerFactory.getLogger(FileLoaderService.class);

    // Returns chunks WITH their source file and line (was List<String>: text only).
    public List<DocumentChunk> loadChunks() throws Exception {
        List<DocumentChunk> chunks = new ArrayList<>();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();

        Resource[] resources =
                resolver.getResources("classpath:documents/*.txt");
        for (Resource resource : resources) {
            // getInputStream() works both from the IDE and from inside a packaged jar;
            // getFile() only works when the resource is a real file on disk.
            String content;
            try (InputStream in = resource.getInputStream()) {
                content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }

            // \R matches any line break (\n, \r\n), so Windows-edited files split correctly.
            String[] lines = content.split("\\R");
            // An index-based loop (instead of for-each) so we know each line's position.
            for (int i = 0; i < lines.length; i++) {

                String text = lines[i].trim();

                if (!text.isEmpty()) {
                    // i is 0-based; editors count lines from 1. Blank lines still count,
                    // so this number matches what you see when you open the file.
                    int lineNumber = i + 1;
                    log.debug("Loaded chunk from {} line {}: {}", resource.getFilename(), lineNumber, text);
                    chunks.add(new DocumentChunk(text, resource.getFilename(), lineNumber));
                }
            }
        }

        log.info("Loaded {} chunks from {} documents", chunks.size(), resources.length);
        return chunks;
    }
}
