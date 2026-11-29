package com.jobshield.ai.investigator;

import java.util.List;
import org.springframework.ai.chat.messages.Message;

public interface SpringAiInvestigatorService {

    String investigate(String sessionId, String userMessage, String userEmail);

    List<String> getSessionsForUser(String userEmail);

    List<String> getAllSessions();

    List<Message> getSessionHistory(String sessionId, String userEmail);
}
