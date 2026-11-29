package com.jobshield.ai.dto;

import java.util.List;

public class CopilotResponse {

    private String verdict;
    private String riskLevel;
    private int confidenceScore;
    private List<String> redFlags;
    private List<String> verificationSteps;
    private String safeReplyDraft;
    private List<String> matchedPatterns;
    private String engineUsed;

    public CopilotResponse() {
    }

    public CopilotResponse(String verdict,
                           String riskLevel,
                           int confidenceScore,
                           List<String> redFlags,
                           List<String> verificationSteps,
                           String safeReplyDraft,
                           List<String> matchedPatterns,
                           String engineUsed) {
        this.verdict = verdict;
        this.riskLevel = riskLevel;
        this.confidenceScore = confidenceScore;
        this.redFlags = redFlags;
        this.verificationSteps = verificationSteps;
        this.safeReplyDraft = safeReplyDraft;
        this.matchedPatterns = matchedPatterns;
        this.engineUsed = engineUsed;
    }

    public String getVerdict() {
        return verdict;
    }

    public void setVerdict(String verdict) {
        this.verdict = verdict;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public int getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(int confidenceScore) {
        this.confidenceScore = confidenceScore;
    }

    public List<String> getRedFlags() {
        return redFlags;
    }

    public void setRedFlags(List<String> redFlags) {
        this.redFlags = redFlags;
    }

    public List<String> getVerificationSteps() {
        return verificationSteps;
    }

    public void setVerificationSteps(List<String> verificationSteps) {
        this.verificationSteps = verificationSteps;
    }

    public String getSafeReplyDraft() {
        return safeReplyDraft;
    }

    public void setSafeReplyDraft(String safeReplyDraft) {
        this.safeReplyDraft = safeReplyDraft;
    }

    public List<String> getMatchedPatterns() {
        return matchedPatterns;
    }

    public void setMatchedPatterns(List<String> matchedPatterns) {
        this.matchedPatterns = matchedPatterns;
    }

    public String getEngineUsed() {
        return engineUsed;
    }

    public void setEngineUsed(String engineUsed) {
        this.engineUsed = engineUsed;
    }
}
