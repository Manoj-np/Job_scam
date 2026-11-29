package com.jobshield.ai.dto;

public class EvaluateResponse {

    private boolean relevancyPassed;
    private boolean factCheckPassed;
    private boolean overallPassed;
    private String relevancyFeedback;
    private String factCheckFeedback;
    private String engineUsed;

    public EvaluateResponse() {
    }

    public EvaluateResponse(boolean relevancyPassed,
                            boolean factCheckPassed,
                            boolean overallPassed,
                            String relevancyFeedback,
                            String factCheckFeedback,
                            String engineUsed) {
        this.relevancyPassed = relevancyPassed;
        this.factCheckPassed = factCheckPassed;
        this.overallPassed = overallPassed;
        this.relevancyFeedback = relevancyFeedback;
        this.factCheckFeedback = factCheckFeedback;
        this.engineUsed = engineUsed;
    }

    public boolean isRelevancyPassed() {
        return relevancyPassed;
    }

    public void setRelevancyPassed(boolean relevancyPassed) {
        this.relevancyPassed = relevancyPassed;
    }

    public boolean isFactCheckPassed() {
        return factCheckPassed;
    }

    public void setFactCheckPassed(boolean factCheckPassed) {
        this.factCheckPassed = factCheckPassed;
    }

    public boolean isOverallPassed() {
        return overallPassed;
    }

    public void setOverallPassed(boolean overallPassed) {
        this.overallPassed = overallPassed;
    }

    public String getRelevancyFeedback() {
        return relevancyFeedback;
    }

    public void setRelevancyFeedback(String relevancyFeedback) {
        this.relevancyFeedback = relevancyFeedback;
    }

    public String getFactCheckFeedback() {
        return factCheckFeedback;
    }

    public void setFactCheckFeedback(String factCheckFeedback) {
        this.factCheckFeedback = factCheckFeedback;
    }

    public String getEngineUsed() {
        return engineUsed;
    }

    public void setEngineUsed(String engineUsed) {
        this.engineUsed = engineUsed;
    }
}
