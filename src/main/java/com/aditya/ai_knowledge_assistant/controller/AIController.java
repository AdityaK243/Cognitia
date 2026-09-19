package com.aditya.ai_knowledge_assistant.controller;

import com.aditya.ai_knowledge_assistant.dto.AskRequest;
import com.aditya.ai_knowledge_assistant.dto.AskResponse;
import com.aditya.ai_knowledge_assistant.service.AIService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/ai")
public class AIController {

    private final AIService aiService;

    public AIController(AIService aiService){
        this.aiService=aiService;
    }

    @PostMapping("/ask")
    public AskResponse ask(@RequestBody AskRequest request)throws Exception{
        String ans=aiService.getAnswer(request.getQuestion());
        return new AskResponse(ans);
    }
}
