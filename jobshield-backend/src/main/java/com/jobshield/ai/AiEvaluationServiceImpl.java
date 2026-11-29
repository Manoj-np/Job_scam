package com.jobshield.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.FactCheckingEvaluator;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.jobshield.ai.dto.EvaluateRequest;
import com.jobshield.ai.dto.EvaluateResponse;

/**
 * Automated LLM-as-a-Judge Evaluation Service using Spring AI's
 * RelevancyEvaluator and FactCheckingEvaluator to detect off-topic outputs
 * and hallucinated scam claims.
 */
@Service
public class AiEvaluationServiceImpl implements AiEvaluationService {

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private ChatClient.Builder chatClientBuilder;

    @Value("${spring.ai.google.genai.api-key:}")
    private String apiKey;

    @Autowired
    public AiEvaluationServiceImpl(ObjectProvider<ChatClient.Builder> chatClientBuilderProvider) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
    }

    AiEvaluationServiceImpl(ChatClient.Builder chatClientBuilder, String apiKey) {
        this.chatClientBuilderProvider = null;
        this.chatClientBuilder = chatClientBuilder;
        this.apiKey = apiKey;
    }

    private ChatClient.Builder getChatClientBuilder() {
        if (chatClientBuilder == null && chatClientBuilderProvider != null) {
            chatClientBuilder = chatClientBuilderProvider.getIfAvailable();
        }
        return chatClientBuilder;
    }

    @Override
    public EvaluateResponse evaluate(EvaluateRequest request) {
        String jobDescription = request.getJobDescription() != null ? request.getJobDescription() : "";
        String aiExplanation = request.getAiExplanation() != null ? request.getAiExplanation() : "";

        List<Document> evidenceDocs = new ArrayList<>();
        evidenceDocs.add(new Document(jobDescription));
        if (request.getRetrievedEvidence() != null) {
            for (String ev : request.getRetrievedEvidence()) {
                if (ev != null && !ev.isBlank()) {
                    evidenceDocs.add(new Document(ev));
                }
            }
        }

        String userQuery = "Evaluate this job posting for scam indicators: " + jobDescription;

        ChatClient.Builder builder = hasConfiguredApiKey() ? getChatClientBuilder() : null;
        if (builder != null) {
            try {
                RelevancyEvaluator relevancyEvaluator = RelevancyEvaluator.builder()
                        .chatClientBuilder(builder)
                        .build();
                FactCheckingEvaluator factCheckingEvaluator = FactCheckingEvaluator.builder(builder)
                        .build();

                EvaluationRequest evalReq = new EvaluationRequest(userQuery, evidenceDocs, aiExplanation);
                EvaluationResponse relRes = relevancyEvaluator.evaluate(evalReq);
                EvaluationResponse factRes = factCheckingEvaluator.evaluate(evalReq);

                boolean relPass = relRes.isPass();
                boolean factPass = factRes.isPass();

                return new EvaluateResponse(
                        relPass,
                        factPass,
                        relPass && factPass,
                        relRes.getFeedback() != null ? relRes.getFeedback() : (relPass ? "Relevant" : "Not relevant"),
                        factRes.getFeedback() != null ? factRes.getFeedback() : (factPass ? "Factually grounded" : "Hallucination detected"),
                        "Spring AI RelevancyEvaluator + FactCheckingEvaluator"
                );
            } catch (Exception ex) {
                System.err.println("Spring AI Evaluator failed, using offline grounding evaluator: " + ex.getMessage());
            }
        }

        return offlineGroundingFallback(jobDescription, evidenceDocs, aiExplanation);
    }

    private EvaluateResponse offlineGroundingFallback(String jobDescription,
                                                      List<Document> evidenceDocs,
                                                      String aiExplanation) {
        StringBuilder corpusBuilder = new StringBuilder(jobDescription.toLowerCase(Locale.ROOT));
        for (Document doc : evidenceDocs) {
            corpusBuilder.append(' ').append(doc.getText().toLowerCase(Locale.ROOT));
        }
        String corpus = corpusBuilder.toString();
        String explanationLower = aiExplanation.toLowerCase(Locale.ROOT);

        boolean relevant = !explanationLower.isBlank()
                && (explanationLower.contains("scam") || explanationLower.contains("fee")
                || explanationLower.contains("risk") || explanationLower.contains("telegram")
                || explanationLower.contains("whatsapp") || explanationLower.contains("legitimate")
                || explanationLower.contains("verify") || explanationLower.contains("domain"));

        // Verify key scam claims cited in explanation actually appear in source text
        List<String> claimMarkers = List.of("telegram", "whatsapp", "usdt", "crypto", "bitcoin",
                "western union", "cashier", "registration fee", "upfront", "gmail", "macbook", "ssn");
        List<String> ungroundedClaims = new ArrayList<>();
        for (String marker : claimMarkers) {
            if (explanationLower.contains(marker) && !corpus.contains(marker)) {
                ungroundedClaims.add(marker);
            }
        }

        boolean factCheckPassed = ungroundedClaims.isEmpty();
        String relFeedback = relevant
                ? "Explanation directly addresses job fraud evaluation."
                : "Explanation does not address job scam or verification signals.";
        String factFeedback = factCheckPassed
                ? "All cited fraud indicators are grounded in the submitted job text/evidence."
                : "Potential hallucination: explanation mentions " + ungroundedClaims + " not present in source text.";

        return new EvaluateResponse(
                relevant,
                factCheckPassed,
                relevant && factCheckPassed,
                relFeedback,
                factFeedback,
                "Offline Grounding Evaluator (Fallback)"
        );
    }

    private boolean hasConfiguredApiKey() {
        return apiKey != null
                && !apiKey.isBlank()
                && !"not-configured".equalsIgnoreCase(apiKey)
                && !"test_api_key".equalsIgnoreCase(apiKey);
    }
}
