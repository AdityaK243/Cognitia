package com.aditya.ai_knowledge_assistant.controller;

import com.aditya.ai_knowledge_assistant.dto.AskRequest;
import com.aditya.ai_knowledge_assistant.dto.AskResponse;
import com.aditya.ai_knowledge_assistant.dto.SourceDto;
import com.aditya.ai_knowledge_assistant.rag.DocumentChunk;
import com.aditya.ai_knowledge_assistant.rag.SimilarityResult;
import com.aditya.ai_knowledge_assistant.service.AIService;
import com.aditya.ai_knowledge_assistant.service.AnswerResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/ai")
public class AIController {

    private final AIService aiService;

    public AIController(AIService aiService){
        this.aiService=aiService;
    }

    // No "throws" needed: AIService only throws AiServiceException (unchecked),
    // and GlobalExceptionHandler turns it into an HTTP 503 response.
    @PostMapping("/ask")
    public AskResponse ask(@RequestBody AskRequest request){
        AnswerResult result = aiService.getAnswer(request.getQuestion());

        // Map internal results to the API's JSON shape (DTOs), numbering them 1, 2, 3...
        // in the same best-first order used for the [n] numbers in the prompt.
        List<SourceDto> sources = new ArrayList<>();
        for (int i = 0; i < result.sources().size(); i++) {
            SimilarityResult r = result.sources().get(i);
            DocumentChunk chunk = r.getChunk();
            sources.add(new SourceDto(i + 1, chunk.file(), chunk.startLine(), chunk.endLine(),
                    chunk.text(), r.getScore()));
        }

        // matched = at least one chunk passed the threshold.
        return new AskResponse(result.answer(), sources, !sources.isEmpty());
    }
}
