package com.jobshield.ai;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.jobshield.ai.dto.AiAnalysisResult;

@Service
public class GeminiServiceImpl implements GeminiService {

    private static final Pattern SCORE_NUMBER_PATTERN = Pattern.compile("(\\d{1,3})");

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private volatile ChatClient chatClient;

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Autowired
    public GeminiServiceImpl(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    GeminiServiceImpl(ChatClient chatClient, String apiKey) {
        this.chatClientBuilderProvider = null;
        this.chatClient = chatClient;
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

    record ScamAssessment(int riskScore, String riskLevel, String reason) {}

    @Override
    public AiAnalysisResult analyzeJob(String jobDescription) {
        String safeDescription = jobDescription != null ? jobDescription : "";

        ChatClient client = hasConfiguredApiKey() ? getChatClient() : null;
        if (client != null) {
            try {
                ScamAssessment assessment = client.prompt()
                        .system("""
                                You are JobShield's Senior Fraud Analyst.
                                Analyze the job posting for scam indicators (upfront payments, fake checks,
                                Telegram/WhatsApp-only interviews, personal email domains, unrealistic pay).
                                Return a riskScore from 0 to 100, riskLevel (LOW, MEDIUM, or HIGH), and a concise reason.
                                """)
                        .user(safeDescription)
                        .call()
                        .entity(ScamAssessment.class);

                if (assessment != null) {
                    int score = Math.max(0, Math.min(100, assessment.riskScore()));
                    String level = normalizeRiskLevel(assessment.riskLevel(), score);
                    String reason = assessment.reason() != null && !assessment.reason().isBlank()
                            ? assessment.reason().trim()
                            : "Analyzed via Spring AI Gemini model.";
                    return new AiAnalysisResult(score, level, reason);
                }
            } catch (Exception ex) {
                System.err.println("Spring AI Gemini call failed, falling back to heuristic engine: " + ex.getMessage());
            }
        }

        return heuristicFallback(safeDescription);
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
        return deriveRiskLevel(score);
    }

    private AiAnalysisResult heuristicFallback(String jobDescription) {
        String lower = jobDescription == null ? "" : jobDescription.toLowerCase();
        int score = 10;
        StringBuilder reasons = new StringBuilder("[Heuristic Engine] ");

        if (lower.contains("registration fee") || lower.contains("upfront payment") || lower.contains("processing fee")
                || lower.contains("send money") || lower.contains("check deposit") || lower.contains("buy equipment")) {
            score += 55;
            reasons.append("Requests upfront fees, check deposits, or equipment payments. ");
        }

        if (lower.contains("telegram") || lower.contains("whatsapp only") || lower.contains("signal")
                || lower.contains("@gmail.com") || lower.contains("@yahoo.com") || lower.contains("@hotmail.com")) {
            score += 25;
            reasons.append("Directs applicant to unofficial communication channels or personal webmail domains. ");
        }

        if (lower.contains("no interview") || lower.contains("immediate hiring") || lower.contains("no experience needed $")
                || lower.contains("$5000/week") || lower.contains("$1000/day")) {
            score += 20;
            reasons.append("Suspiciously high compensation or promises immediate hiring without interview verification. ");
        }

        score = Math.min(score, 100);
        String level = deriveRiskLevel(score);
        if (reasons.toString().equals("[Heuristic Engine] ")) {
            reasons.append("Standard job description syntax. No prominent scam patterns identified.");
        }

        return new AiAnalysisResult(score, level, reasons.toString().trim());
    }

    AiAnalysisResult parseResponse(String text) {
        if (text == null || text.isBlank()) {
            return new AiAnalysisResult(50, "MEDIUM", "AI response was empty; defaulted to manual review.");
        }

        int riskScore = 0;
        String riskLevel = "";
        StringBuilder reasonBuilder = new StringBuilder();
        boolean inReason = false;

        String[] lines = text.split("\\r?\\n");
        for (String rawLine : lines) {
            String line = rawLine.replace("**", "").trim();
            String lower = line.toLowerCase();

            if (lower.startsWith("risk score:")) {
                inReason = false;
                String scorePart = line.substring(line.indexOf(':') + 1).trim();
                Matcher matcher = SCORE_NUMBER_PATTERN.matcher(scorePart);
                if (matcher.find()) {
                    riskScore = Math.max(0, Math.min(100, Integer.parseInt(matcher.group(1))));
                }
            } else if (lower.startsWith("risk level:")) {
                inReason = false;
                String levelPart = line.substring(line.indexOf(':') + 1).trim().toUpperCase();
                if (levelPart.contains("HIGH")) {
                    riskLevel = "HIGH";
                } else if (levelPart.contains("MEDIUM")) {
                    riskLevel = "MEDIUM";
                } else if (levelPart.contains("LOW")) {
                    riskLevel = "LOW";
                }
            } else if (lower.startsWith("reason:")) {
                inReason = true;
                String firstPart = line.substring(line.indexOf(':') + 1).trim();
                if (!firstPart.isEmpty()) {
                    reasonBuilder.append(firstPart);
                }
            } else if (inReason && !line.isEmpty()) {
                if (reasonBuilder.length() > 0) {
                    reasonBuilder.append(' ');
                }
                reasonBuilder.append(line);
            }
        }

        if (riskLevel.isEmpty()) {
            riskLevel = deriveRiskLevel(riskScore);
        }

        String reason = reasonBuilder.toString().trim();
        if (reason.isEmpty()) {
            reason = text.trim();
        }

        return new AiAnalysisResult(riskScore, riskLevel, reason);
    }

    private String deriveRiskLevel(int score) {
        return score >= 65 ? "HIGH" : (score >= 35 ? "MEDIUM" : "LOW");
    }
}
