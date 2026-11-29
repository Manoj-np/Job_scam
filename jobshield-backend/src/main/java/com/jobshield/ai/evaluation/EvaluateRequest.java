package com.jobshield.ai.evaluation;

import java.util.List;

public class EvaluateRequest {

    private String userQuestion;
    private String aiResponse;
    private List<String> contextDocuments;

    public EvaluateRequest() {}

    public EvaluateRequest(String userQuestion, String aiResponse, List<String> contextDocuments) {
        this.userQuestion = userQuestion;
        this.aiResponse = aiResponse;
        this.contextDocuments = contextDocuments;
    }

    public String getUserQuestion() {
        return userQuestion;
    }

    public void setUserQuestion(String userQuestion) {
        this.userQuestion = userQuestion;
    }

    public String getAiResponse() {
        return aiResponse;
    }

    public void setAiResponse(String aiResponse) {
        this.aiResponse = aiResponse;
    }

    public List<String> getContextDocuments() {
        return contextDocuments;
    }

    public void setContextDocuments(List<String> contextDocuments) {
        this.contextDocuments = contextDocuments;
    }
}
