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

// Reads the documents and turns them into chunks.
// Its own job is READING files; HOW a file is cut into chunks is delegated to a Chunker
// (Single Responsibility). Before chunking, every non-empty line was one chunk.
@Service
public class FileLoaderService {

    private static final Logger log = LoggerFactory.getLogger(FileLoaderService.class);

    private final Chunker chunker;

    // Spring injects the Chunker bean (today: SentenceWindowChunker, the only implementation).
    public FileLoaderService(Chunker chunker) {
        this.chunker = chunker;
    }

    // Returns chunks WITH their source file and line range.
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

            List<DocumentChunk> fileChunks = chunker.chunk(resource.getFilename(), content);
            for (DocumentChunk chunk : fileChunks) {
                log.debug("Chunk from {} lines {}-{}: {}",
                        chunk.file(), chunk.startLine(), chunk.endLine(), chunk.text());
            }
            chunks.addAll(fileChunks);
        }

        log.info("Loaded {} chunks from {} documents", chunks.size(), resources.length);
        return chunks;
    }
}
