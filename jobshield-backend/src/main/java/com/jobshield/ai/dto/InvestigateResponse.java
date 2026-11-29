package com.jobshield.ai.dto;

public class InvestigateResponse {

    private String sessionId;
    private String reply;
    private int turnCount;
    private boolean piiRedacted;
    private String engineUsed;

    public InvestigateResponse() {
    }

    public InvestigateResponse(String sessionId,
                               String reply,
                               int turnCount,
                               boolean piiRedacted,
                               String engineUsed) {
        this.sessionId = sessionId;
        this.reply = reply;
        this.turnCount = turnCount;
        this.piiRedacted = piiRedacted;
        this.engineUsed = engineUsed;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }

    public int getTurnCount() {
        return turnCount;
    }

    public void setTurnCount(int turnCount) {
        this.turnCount = turnCount;
    }

    public boolean isPiiRedacted() {
        return piiRedacted;
    }

    public void setPiiRedacted(boolean piiRedacted) {
        this.piiRedacted = piiRedacted;
    }

    public String getEngineUsed() {
        return engineUsed;
    }

    public void setEngineUsed(String engineUsed) {
        this.engineUsed = engineUsed;
    }
}
