package com.jobshield.ai.dto;

import jakarta.validation.constraints.NotBlank;

public class CopilotRequest {

    @NotBlank(message = "Message or recruiter text is required")
    private String message;

    private String companyName;

    public CopilotRequest() {
    }

    public CopilotRequest(String message, String companyName) {
        this.message = message;
        this.companyName = companyName;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }
}
