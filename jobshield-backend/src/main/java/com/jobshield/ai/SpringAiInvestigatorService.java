package com.jobshield.ai;

import java.util.List;

import com.jobshield.ai.dto.InvestigateRequest;
import com.jobshield.ai.dto.InvestigateResponse;

public interface SpringAiInvestigatorService {

    InvestigateResponse investigate(InvestigateRequest request);

    void clearSession(String sessionId);

    List<String> listUserSessions();
}
