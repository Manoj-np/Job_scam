package com.jobshield.ai.investigator;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * AI Investigator Service grounded in historical scam knowledge via RAG (QuestionAnswerAdvisor)
 * with conversation turns persisted across sessions using JdbcChatMemoryRepository.
 */
@Service
public class SpringAiInvestigatorServiceImpl implements SpringAiInvestigatorService {

    private static final Logger log = LoggerFactory.getLogger(SpringAiInvestigatorServiceImpl.class);

    private final ChatClient chatClient;
    private final QuestionAnswerAdvisor questionAnswerAdvisor;
    private final ChatMemory chatMemory;
    private final ChatMemoryRepository chatMemoryRepository;
    private final VectorStore vectorStore;

    public SpringAiInvestigatorServiceImpl(
            ChatClient chatClient,
            QuestionAnswerAdvisor questionAnswerAdvisor,
            ChatMemory chatMemory,
            ObjectProvider<ChatMemoryRepository> chatMemoryRepositoryProvider,
            VectorStore vectorStore) {

        this.chatClient = chatClient;
        this.questionAnswerAdvisor = questionAnswerAdvisor;
        this.chatMemory = chatMemory;
        this.chatMemoryRepository = chatMemoryRepositoryProvider.getIfAvailable();
        this.vectorStore = vectorStore;
    }

    private String getScopedSessionId(String email, String sessionId) {
        String cleanEmail = (email != null && !email.isBlank()) ? email.trim().toLowerCase() : "demo@jobshield.com";
        String cleanSession = (sessionId != null && !sessionId.isBlank()) ? sessionId.trim() : "default";
        String candidate = "user:" + cleanEmail + ":" + cleanSession;
        if (candidate.length() <= 36) {
            return candidate;
        }
        // Fit within standard 36-char VARCHAR limit (schema-h2.sql / schema-mysql.sql)
        String hash = Integer.toHexString(cleanEmail.hashCode());
        String prefix = "u:" + hash + ":";
        int remaining = 36 - prefix.length();
        String sessionPart = cleanSession.length() > remaining ? cleanSession.substring(0, remaining) : cleanSession;
        return prefix + sessionPart;
    }

    @Override
    public String investigate(String sessionId, String userMessage, String userEmail) {
        String scopedSessionId = getScopedSessionId(userEmail, sessionId);
        log.info("Executing investigator inquiry for scoped thread [{}]", scopedSessionId);

        try {
            // Attempt ChatClient call with RAG QuestionAnswerAdvisor and persistent conversation ID
            String response = chatClient.prompt()
                    .user(userMessage)
                    .advisors(questionAnswerAdvisor)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, scopedSessionId))
                    .call()
                    .content();

            if (response != null && !response.isBlank()) {
                // Ensure turns are recorded in chat memory
                chatMemory.add(scopedSessionId, List.of(
                        new UserMessage(userMessage),
                        new AssistantMessage(response)
                ));
                return response;
            }
        } catch (Exception e) {
            log.warn("Direct ChatClient/Advisor execution failed, activating grounded local RAG fallback: {}", e.getMessage());
        }

        // Grounded semantic RAG fallback
        List<Document> matchedDocs = Collections.emptyList();
        try {
            matchedDocs = vectorStore.similaritySearch(
                    SearchRequest.builder().query(userMessage).topK(3).build()
            );
        } catch (Exception e) {
            log.warn("VectorStore similarity lookup failed: {}", e.getMessage());
        }

        StringBuilder responseBuilder = new StringBuilder();
        if (!matchedDocs.isEmpty()) {
            responseBuilder.append("JobShield RAG Grounding Report: Identified ")
                    .append(matchedDocs.size())
                    .append(" closely related historical scam patterns in database:\n");

            for (Document doc : matchedDocs) {
                Object company = doc.getMetadata().getOrDefault("companyName", "Unknown");
                Object riskScore = doc.getMetadata().getOrDefault("riskScore", "HIGH");
                responseBuilder.append("• [").append(company).append("] (Risk Score: ").append(riskScore).append("/100): ")
                        .append(doc.getText().length() > 140 ? doc.getText().substring(0, 140) + "..." : doc.getText())
                        .append("\n");
            }

            responseBuilder.append("\nGuidance: Do not wire funds, purchase pre-employment software, or contact recruiters on Telegram.");
        } else {
            responseBuilder.append("JobShield Investigator: Evaluated scenario against threat memory. ")
                    .append("Legitimate companies will never require upfront fees or equipment check deposits.");
        }

        String fallbackResponse = responseBuilder.toString();

        // Persist interaction in ChatMemory
        try {
            chatMemory.add(scopedSessionId, List.of(
                    new UserMessage(userMessage),
                    new AssistantMessage(fallbackResponse)
            ));
        } catch (Exception e) {
            log.warn("Could not save to chat memory: {}", e.getMessage());
        }

        return fallbackResponse;
    }

    @Override
    public List<String> getSessionsForUser(String userEmail) {
        String cleanEmail = (userEmail != null && !userEmail.isBlank()) ? userEmail.trim().toLowerCase() : "demo@jobshield.com";
        String prefix1 = "user:" + cleanEmail + ":";
        String prefix2 = "u:" + Integer.toHexString(cleanEmail.hashCode()) + ":";

        if (chatMemoryRepository != null) {
            try {
                return chatMemoryRepository.findConversationIds().stream()
                        .filter(id -> id.startsWith(prefix1) || id.startsWith(prefix2))
                        .map(id -> id.startsWith(prefix1) ? id.substring(prefix1.length()) : id.substring(prefix2.length()))
                        .distinct()
                        .collect(Collectors.toList());
            } catch (Exception e) {
                log.warn("Could not query chat memory repository: {}", e.getMessage());
            }
        }
        return List.of("default-session", "equipment-scam-investigation");
    }

    @Override
    public List<String> getAllSessions() {
        if (chatMemoryRepository != null) {
            try {
                return chatMemoryRepository.findConversationIds();
            } catch (Exception e) {
                log.warn("Could not fetch all conversation IDs: {}", e.getMessage());
            }
        }
        return List.of("user:demo@jobshield.com:default-session");
    }

    @Override
    public List<Message> getSessionHistory(String sessionId, String userEmail) {
        String scopedSessionId = getScopedSessionId(userEmail, sessionId);
        try {
            return chatMemory.get(scopedSessionId);
        } catch (Exception e) {
            log.warn("Failed retrieving chat memory for [{}]: {}", scopedSessionId, e.getMessage());
            return Collections.emptyList();
        }
    }
}
