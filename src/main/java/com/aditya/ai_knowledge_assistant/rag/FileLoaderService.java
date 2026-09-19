package com.aditya.ai_knowledge_assistant.rag;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class FileLoaderService {

    public List<String> loadChunks() throws  Exception{
//        String data= Files.readString(Path.of(("data.txt")));
//
//        // Split the line
//        return Arrays.stream(data.split("\n"))
//                .map(String::trim)
//                .filter(line->!line.isEmpty())
//                .toList();
        List<String> chunks = new ArrayList<>();
        PathMatchingResourcePatternResolver resolver= new PathMatchingResourcePatternResolver();

        Resource[] resources =
                resolver.getResources("classpath:documents/*.txt");
        for(Resource resource:resources){
            String content =
                    Files.readString(resource.getFile().toPath());
            String[] lines = content.split("\n");
            for (String line : lines) {

                line = line.trim();

                if (!line.isEmpty()) {
                    System.out.println("Loaded chunk: " + line);
                    chunks.add(line);
                }
            }
        }

        return chunks;

    }
}
