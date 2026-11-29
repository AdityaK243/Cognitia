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

    public List<String> loadChunks() throws Exception {
        List<String> chunks = new ArrayList<>();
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
            for (String line : lines) {

                line = line.trim();

                if (!line.isEmpty()) {
                    log.debug("Loaded chunk from {}: {}", resource.getFilename(), line);
                    chunks.add(line);
                }
            }
        }

        log.info("Loaded {} chunks from {} documents", chunks.size(), resources.length);
        return chunks;
    }
}
