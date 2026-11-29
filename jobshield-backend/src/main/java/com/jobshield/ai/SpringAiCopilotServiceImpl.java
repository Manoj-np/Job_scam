package com.jobshield.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.jobshield.ai.dto.CopilotRequest;
import com.jobshield.ai.dto.CopilotResponse;

/**
 * Spring AI Copilot service combining ChatClient structured output (.entity)
 * with @Tool function calling (JobScamTools) and deterministic fallback.
 */
@Service
public class SpringAiCopilotServiceImpl implements SpringAiCopilotService {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private volatile ChatClient chatClient;
    private final JobScamTools jobScamTools;

    @Value("${spring.ai.google.genai.api-key:}")
    private String apiKey;

    @Autowired
    public SpringAiCopilotServiceImpl(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
                                      JobScamTools jobScamTools) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.jobScamTools = jobScamTools;
    }

    SpringAiCopilotServiceImpl(ChatClient chatClient, JobScamTools jobScamTools, String apiKey) {
        this.chatClientBuilderProvider = null;
        this.chatClient = chatClient;
        this.jobScamTools = jobScamTools;
        this.apiKey = apiKey;
    }

    private ChatClient getChatClient() {
        if (chatClient == null && chatClientBuilderProvider != null) {
            ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
            if (builder != null) {
                chatClient = builder.build();
            }
        }
        return chatClient;
    }

    record CopilotAdvice(
            String verdict,
            String riskLevel,
            int confidenceScore,
            List<String> redFlags,
            List<String> verificationSteps,
            String safeReplyDraft
    ) {}

    @Override
    public CopilotResponse advise(CopilotRequest request) {
        String message = request != null && request.getMessage() != null ? request.getMessage().trim() : "";
        String companyName = request != null && request.getCompanyName() != null ? request.getCompanyName().trim() : "";

        List<String> matchedPatterns = extractPatternList(message);

        ChatClient client = hasConfiguredApiKey() ? getChatClient() : null;
        if (client != null) {
            try {
                String userPrompt = companyName.isEmpty()
                        ? "Evaluate this recruiter message or job inquiry:\n" + message
                        : "Company: " + companyName + "\nEvaluate this recruiter message or job inquiry:\n" + message;

                CopilotAdvice advice = client.prompt()
                        .system("""
                                You are the JobShield AI Scam Defense Copilot.
                                Use the available tools to inspect JobShield scam pattern tags and company fraud history when relevant.
                                Provide:
                                - verdict: concise 1-2 sentence safety verdict
                                - riskLevel: LOW, MEDIUM, or HIGH
                                - confidenceScore: integer 0 to 100
                                - redFlags: concrete warning signs found (empty list if legitimate)
                                - verificationSteps: 3 practical verification steps for the candidate
                                - safeReplyDraft: a polite, non-committal reply template the candidate can send
                                """)
                        .user(userPrompt)
                        .tools(jobScamTools)
                        .call()
                        .entity(CopilotAdvice.class);

                if (advice != null) {
                    int score = Math.max(0, Math.min(100, advice.confidenceScore()));
                    String level = normalizeRiskLevel(advice.riskLevel(), score);
                    return new CopilotResponse(
                            advice.verdict(),
                            level,
                            score,
                            advice.redFlags() != null ? advice.redFlags() : List.of(),
                            advice.verificationSteps() != null ? advice.verificationSteps() : List.of(),
                            advice.safeReplyDraft(),
                            matchedPatterns,
                            "Spring AI 2.0 ChatClient + Tool Calling (Gemini 2.5 Flash)"
                    );
                }
            } catch (Exception ex) {
                System.err.println("Spring AI Copilot failed, using offline copilot fallback: " + ex.getMessage());
            }
        }

        return offlineCopilotFallback(message, companyName, matchedPatterns);
    }

    private CopilotResponse offlineCopilotFallback(String message,
                                                   String companyName,
                                                   List<String> matchedPatterns) {
        String lower = message.toLowerCase();
        List<String> redFlags = new ArrayList<>();
        int score = 15;

        if (lower.contains("fee") || lower.contains("deposit") || lower.contains("check")
                || lower.contains("wire") || lower.contains("usdt") || lower.contains("crypto")
                || lower.contains("equipment")) {
            score += 50;
            redFlags.add("Requests upfront payment, security deposit, crypto transfer, or check-cashing for equipment.");
        }
        if (lower.contains("telegram") || lower.contains("whatsapp") || lower.contains("signal")
                || lower.contains("@gmail.com") || lower.contains("@yahoo.com")) {
            score += 25;
            redFlags.add("Moves recruitment off official corporate domains onto Telegram/WhatsApp or free webmail.");
        }
        if (lower.contains("no interview") || lower.contains("immediate") || lower.contains("urgent")
                || lower.contains("ssn") || lower.contains("bank")) {
            score += 15;
            redFlags.add("Applies urgency pressure or requests sensitive identity/banking details prematurely.");
        }

        String historyNote = "";
        if (!companyName.isBlank()) {
            historyNote = jobScamTools.lookupCompanyFraudHistory(companyName);
            if (historyNote.contains("high-risk reports=") && !historyNote.contains("high-risk reports=0")) {
                score = Math.max(score, 85);
                redFlags.add("Prior JobShield history alert: " + historyNote);
            }
        }

        score = Math.min(score, 100);
        String riskLevel = normalizeRiskLevel("", score);

        String verdict = switch (riskLevel) {
            case "HIGH" -> "High probability of employment fraud. Do not send money, deposit checks, or share personal banking/ID documents.";
            case "MEDIUM" -> "Suspicious recruitment signals detected. Verify the recruiter's corporate identity before continuing.";
            default -> "No major scam markers detected in this message, though standard corporate verification is still recommended.";
        };
        if (!historyNote.isBlank() && !historyNote.startsWith("No prior")) {
            verdict = verdict + " (" + historyNote + ")";
        }

        List<String> verificationSteps = List.of(
                "Verify the sender's email domain matches the company's official website (WHOIS / careers portal).",
                "Cross-check the job requisition ID directly on the employer's official careers page.",
                "Never accept mailed checks for equipment purchases or pay refundable onboarding/security fees."
        );

        String safeReplyDraft = "HIGH".equals(riskLevel)
                ? "Thank you for reaching out. Per my personal security policy, I only apply and interview through verified corporate portals and @company.com email addresses, and I cannot process upfront payments or check deposits. Please send the official job requisition link if this role is listed on your careers site."
                : "Thank you for the details. Could you please share the official job requisition link on your company's careers portal and confirm from a corporate email address so I can proceed?";

        return new CopilotResponse(
                verdict,
                riskLevel,
                score,
                redFlags,
                verificationSteps,
                safeReplyDraft,
                matchedPatterns,
                "JobShield Offline Heuristic Copilot (+ JobScamTools)"
        );
    }

    private List<String> extractPatternList(String message) {
        String raw = jobScamTools.extractScamPatternTags(message);
        if (raw == null || raw.isBlank() || "NONE".equals(raw)) {
            return List.of();
        }
        return Arrays.stream(raw.split("\\|"))
                .filter(s -> !s.isBlank())
                .toList();
    }

    private boolean hasConfiguredApiKey() {
        return apiKey != null
                && !apiKey.isBlank()
                && !"not-configured".equalsIgnoreCase(apiKey)
                && !"test_api_key".equalsIgnoreCase(apiKey);
    }

    private String normalizeRiskLevel(String raw, int score) {
        if (raw != null) {
            String upper = raw.trim().toUpperCase();
            if (upper.contains("HIGH")) return "HIGH";
            if (upper.contains("MEDIUM")) return "MEDIUM";
            if (upper.contains("LOW")) return "LOW";
        }
        return score >= 65 ? "HIGH" : (score >= 35 ? "MEDIUM" : "LOW");
    }
}
