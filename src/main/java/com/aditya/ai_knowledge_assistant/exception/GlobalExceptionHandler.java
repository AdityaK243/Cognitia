package com.aditya.ai_knowledge_assistant.exception;

import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    public Map<String,String> handleException(Exception e){
        return Map.of("error","Something went wrong",
                "message",e.getMessage());
    }
}
