package com.aditya.ai_knowledge_assistant.dto;

public class AskResponse {
    private  String answer;

    public  AskResponse(String answer){
        this.answer= answer;
    }
    public String getAnswer(){
        return  answer;
    }
}

