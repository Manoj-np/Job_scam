package com.jobshield.ai.dto;

import jakarta.validation.constraints.NotBlank;

public class InvestigateRequest {

    private String sessionId;

    @NotBlank(message = "Message is required")
    private String message;

    public InvestigateRequest() {
    }

    public InvestigateRequest(String sessionId, String message) {
        this.sessionId = sessionId;
        this.message = message;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
