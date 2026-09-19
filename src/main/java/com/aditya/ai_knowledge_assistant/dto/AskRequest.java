package com.aditya.ai_knowledge_assistant.dto;

public class AskRequest {
    private  String question;

    public AskRequest(String question){
        this.question=question;
    }

    public String getQuestion(){
        return  question;
    }

    public void setQuestion(String question){
        this.question=question;
    }
}
