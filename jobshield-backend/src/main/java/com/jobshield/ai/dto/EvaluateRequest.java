package com.jobshield.ai.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;

public class EvaluateRequest {

    @NotBlank(message = "Job description is required")
    private String jobDescription;

    @NotBlank(message = "AI explanation is required")
    private String aiExplanation;

    private List<String> retrievedEvidence;

    public EvaluateRequest() {
    }

    public EvaluateRequest(String jobDescription, String aiExplanation, List<String> retrievedEvidence) {
        this.jobDescription = jobDescription;
        this.aiExplanation = aiExplanation;
        this.retrievedEvidence = retrievedEvidence;
    }

    public String getJobDescription() {
        return jobDescription;
    }

    public void setJobDescription(String jobDescription) {
        this.jobDescription = jobDescription;
    }

    public String getAiExplanation() {
        return aiExplanation;
    }

    public void setAiExplanation(String aiExplanation) {
        this.aiExplanation = aiExplanation;
    }

    public List<String> getRetrievedEvidence() {
        return retrievedEvidence;
    }

    public void setRetrievedEvidence(List<String> retrievedEvidence) {
        this.retrievedEvidence = retrievedEvidence;
    }
}
