package com.jobshield.ai.evaluation;

import java.util.LinkedHashMap;
import java.util.Map;

public class EvaluateResponse {

    private boolean overallPass;
    private boolean relevancyPass;
    private float relevancyScore;
    private String relevancyFeedback;

    private boolean factCheckingPass;
    private float factCheckingScore;
    private String factCheckingFeedback;

    private String evaluationMode;
    private Map<String, Object> details = new LinkedHashMap<>();

    public EvaluateResponse() {}

    public EvaluateResponse(boolean overallPass,
                            boolean relevancyPass, float relevancyScore, String relevancyFeedback,
                            boolean factCheckingPass, float factCheckingScore, String factCheckingFeedback,
                            String evaluationMode) {
        this.overallPass = overallPass;
        this.relevancyPass = relevancyPass;
        this.relevancyScore = relevancyScore;
        this.relevancyFeedback = relevancyFeedback;
        this.factCheckingPass = factCheckingPass;
        this.factCheckingScore = factCheckingScore;
        this.factCheckingFeedback = factCheckingFeedback;
        this.evaluationMode = evaluationMode;
    }

    public boolean isOverallPass() {
        return overallPass;
    }

    public void setOverallPass(boolean overallPass) {
        this.overallPass = overallPass;
    }

    public boolean isRelevancyPass() {
        return relevancyPass;
    }

    public void setRelevancyPass(boolean relevancyPass) {
        this.relevancyPass = relevancyPass;
    }

    public float getRelevancyScore() {
        return relevancyScore;
    }

    public void setRelevancyScore(float relevancyScore) {
        this.relevancyScore = relevancyScore;
    }

    public String getRelevancyFeedback() {
        return relevancyFeedback;
    }

    public void setRelevancyFeedback(String relevancyFeedback) {
        this.relevancyFeedback = relevancyFeedback;
    }

    public boolean isFactCheckingPass() {
        return factCheckingPass;
    }

    public void setFactCheckingPass(boolean factCheckingPass) {
        this.factCheckingPass = factCheckingPass;
    }

    public float getFactCheckingScore() {
        return factCheckingScore;
    }

    public void setFactCheckingScore(float factCheckingScore) {
        this.factCheckingScore = factCheckingScore;
    }

    public String getFactCheckingFeedback() {
        return factCheckingFeedback;
    }

    public void setFactCheckingFeedback(String factCheckingFeedback) {
        this.factCheckingFeedback = factCheckingFeedback;
    }

    public String getEvaluationMode() {
        return evaluationMode;
    }

    public void setEvaluationMode(String evaluationMode) {
        this.evaluationMode = evaluationMode;
    }

    public Map<String, Object> getDetails() {
        return details;
    }

    public void setDetails(Map<String, Object> details) {
        this.details = details;
    }
}
