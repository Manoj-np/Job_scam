package com.jobshield.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.jobshield.ai.dto.InvestigateRequest;
import com.jobshield.ai.dto.InvestigateResponse;

/**
 * Multi-turn Scam Investigator powered by Spring AI ChatClient,
 * persistent JDBC MessageChatMemoryAdvisor, QuestionAnswerAdvisor (Semantic RAG),
 * PiiRedactionAdvisor, and JobScamTools.
 */
@Service
public class SpringAiInvestigatorServiceImpl implements SpringAiInvestigatorService {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private volatile ChatClient chatClient;
    private final ChatMemory chatMemory;
    private final ChatMemoryRepository chatMemoryRepository;
    private final PiiRedactionAdvisor piiRedactionAdvisor;
    private final JobScamTools jobScamTools;
    private final QuestionAnswerAdvisor questionAnswerAdvisor;

    @Value("${spring.ai.google.genai.api-key:}")
    private String apiKey;

    @Autowired
    public SpringAiInvestigatorServiceImpl(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
                                           ChatMemory chatMemory,
                                           ObjectProvider<ChatMemoryRepository> chatMemoryRepositoryProvider,
                                           PiiRedactionAdvisor piiRedactionAdvisor,
                                           JobScamTools jobScamTools,
                                           ObjectProvider<QuestionAnswerAdvisor> qaAdvisorProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.chatMemory = chatMemory;
        this.chatMemoryRepository = chatMemoryRepositoryProvider.getIfAvailable();
        this.piiRedactionAdvisor = piiRedactionAdvisor;
        this.jobScamTools = jobScamTools;
        this.questionAnswerAdvisor = qaAdvisorProvider.getIfAvailable();
    }

    SpringAiInvestigatorServiceImpl(ChatClient.Builder builder,
                                    ChatMemory chatMemory,
                                    PiiRedactionAdvisor piiRedactionAdvisor,
                                    JobScamTools jobScamTools,
                                    String apiKey) {
        this(builder, chatMemory, null, piiRedactionAdvisor, jobScamTools, null, apiKey);
    }

    SpringAiInvestigatorServiceImpl(ChatClient.Builder builder,
                                    ChatMemory chatMemory,
                                    ChatMemoryRepository chatMemoryRepository,
                                    PiiRedactionAdvisor piiRedactionAdvisor,
                                    JobScamTools jobScamTools,
                                    QuestionAnswerAdvisor questionAnswerAdvisor,
                                    String apiKey) {
        this.chatClientBuilderProvider = null;
        this.chatMemory = chatMemory;
        this.chatMemoryRepository = chatMemoryRepository;
        this.piiRedactionAdvisor = piiRedactionAdvisor;
        this.jobScamTools = jobScamTools;
        this.questionAnswerAdvisor = questionAnswerAdvisor;
        this.apiKey = apiKey;
        this.chatClient = builder != null ? buildInvestigatorClient(builder) : null;
    }

    private ChatClient getChatClient() {
        if (chatClient == null && chatClientBuilderProvider != null) {
            ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
            if (builder != null) {
                chatClient = buildInvestigatorClient(builder);
            }
        }
        return chatClient;
    }

    private ChatClient buildInvestigatorClient(ChatClient.Builder builder) {
        List<org.springframework.ai.chat.client.advisor.api.Advisor> advisors = new ArrayList<>();
        advisors.add(piiRedactionAdvisor);
        advisors.add(MessageChatMemoryAdvisor.builder(chatMemory).build());
        if (questionAnswerAdvisor != null) {
            advisors.add(questionAnswerAdvisor);
        }

        return builder
                .defaultSystem("""
                        You are JobShield's Multi-Turn Fraud Investigator.
                        Help job seekers investigate suspicious recruiters step by step across multiple turns.
                        Remember details shared in earlier turns of this conversation, and reference retrieved historical scam cases when relevant.
                        Use JobScamTools whenever inspecting scam tags or company history.
                        Keep responses concise, actionable, and security-focused.
                        """)
                .defaultAdvisors(advisors)
                .defaultTools(jobScamTools)
                .build();
    }

    @Override
    public InvestigateResponse investigate(InvestigateRequest request) {
        String rawSessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : "inv-" + UUID.randomUUID().toString().substring(0, 8);

        String conversationId = scopeConversationId(rawSessionId);
        String rawMessage = request.getMessage() != null ? request.getMessage().trim() : "";
        boolean piiRedacted = piiRedactionAdvisor.containsSensitivePii(rawMessage);

        ChatClient client = hasConfiguredApiKey() ? getChatClient() : null;
        if (client != null) {
            try {
                String reply = client.prompt()
                        .user(rawMessage)
                        .advisors(spec -> spec.param(ChatMemory.CONVERSATION_ID, conversationId))
                        .call()
                        .content();

                if (reply != null && !reply.isBlank()) {
                    int turns = countUserTurns(conversationId);
                    return new InvestigateResponse(
                            rawSessionId,
                            reply.trim(),
                            turns,
                            piiRedacted,
                            "Spring AI 2.0 ChatClient + JDBC ChatMemory + QuestionAnswerAdvisor + PiiRedactionAdvisor"
                    );
                }
            } catch (Exception ex) {
                System.err.println("Spring AI Investigator failed, falling back to offline memory investigator: " + ex.getMessage());
            }
        }

        return offlineInvestigate(rawSessionId, conversationId, rawMessage, piiRedacted);
    }

    @Override
    public void clearSession(String sessionId) {
        if (sessionId != null && !sessionId.isBlank()) {
            chatMemory.clear(scopeConversationId(sessionId.trim()));
        }
    }

    @Override
    public List<String> listUserSessions() {
        if (chatMemoryRepository == null) {
            return List.of();
        }
        String prefix = resolveAuthenticatedPrefix();
        List<String> allIds = chatMemoryRepository.findConversationIds();
        if (prefix.isEmpty()) {
            return allIds;
        }
        return allIds.stream()
                .filter(id -> id.startsWith(prefix))
                .map(id -> id.substring(prefix.length()))
                .toList();
    }

    private String scopeConversationId(String rawSessionId) {
        String prefix = resolveAuthenticatedPrefix();
        String candidate = prefix.isEmpty() ? rawSessionId : (prefix + rawSessionId);
        if (candidate.length() <= 36) {
            return candidate;
        }
        int maxTail = Math.max(8, 36 - prefix.length());
        String tail = rawSessionId.length() > maxTail
                ? Integer.toHexString(rawSessionId.hashCode()) + "-" + rawSessionId.substring(rawSessionId.length() - Math.min(8, maxTail - 9))
                : rawSessionId;
        String scoped = prefix + tail;
        return scoped.length() <= 36 ? scoped : scoped.substring(0, 36);
    }

    private String resolveAuthenticatedPrefix() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return "";
        }
        String email = auth.getName();
        if (email == null || email.isBlank() || "anonymousUser".equalsIgnoreCase(email)) {
            return "";
        }
        String shortHash = Integer.toHexString(email.toLowerCase().hashCode());
        return "u" + shortHash + ":";
    }

    private InvestigateResponse offlineInvestigate(String publicSessionId,
                                                 String conversationId,
                                                 String rawMessage,
                                                 boolean piiRedacted) {
        String sanitized = piiRedactionAdvisor.redact(rawMessage);
        List<Message> priorHistory = chatMemory.get(conversationId);

        StringBuilder combinedContext = new StringBuilder();
        for (Message msg : priorHistory) {
            combinedContext.append(msg.getText()).append('\n');
        }
        combinedContext.append(sanitized);

        String tags = jobScamTools.extractScamPatternTags(combinedContext.toString());
        String lower = combinedContext.toString().toLowerCase();

        StringBuilder reply = new StringBuilder();
        if (piiRedacted) {
            reply.append("[Security Guardrail] Sensitive SSN/account digits were automatically redacted before storage/analysis. ");
        }

        if (tags.contains("FEE") || lower.contains("check") || lower.contains("usdt") || lower.contains("wire")) {
            reply.append("Cumulative signals across this thread point to a HIGH-RISK advance-fee or fake-check scheme");
            if (!"NONE".equals(tags)) {
                reply.append(" (Detected tags: ").append(tags).append(")");
            }
            reply.append(". Stop all financial transfers immediately, do not deposit any mailed checks, and report the recruiter account.");
        } else if (tags.contains("TELEGRAM") || tags.contains("WHATSAPP") || lower.contains("@gmail.com")) {
            reply.append("Warning: Moving interviews onto Telegram/WhatsApp or personal webmail is a common scam tactic");
            if (!"NONE".equals(tags)) {
                reply.append(" (Tags: ").append(tags).append(")");
            }
            reply.append(". Ask them to email you from the verified corporate domain and share the official careers portal link.");
        } else {
            reply.append("I've logged this turn in your persistent investigation session. Share the recruiter's email domain, interview platform, or any payment/software requests so I can cross-check for scam indicators.");
        }

        chatMemory.add(conversationId, new UserMessage(sanitized));
        chatMemory.add(conversationId, new AssistantMessage(reply.toString()));

        int turns = countUserTurns(conversationId);
        return new InvestigateResponse(
                publicSessionId,
                reply.toString(),
                turns,
                piiRedacted,
                "Offline Investigator (+ Persistent ChatMemory & PiiRedactionAdvisor)"
        );
    }

    private int countUserTurns(String conversationId) {
        return (int) chatMemory.get(conversationId).stream()
                .filter(m -> m instanceof UserMessage)
                .count();
    }

    private boolean hasConfiguredApiKey() {
        return apiKey != null
                && !apiKey.isBlank()
                && !"not-configured".equalsIgnoreCase(apiKey)
                && !"test_api_key".equalsIgnoreCase(apiKey);
    }
}
