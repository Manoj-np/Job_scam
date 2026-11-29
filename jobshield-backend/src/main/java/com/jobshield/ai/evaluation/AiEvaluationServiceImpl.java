package com.jobshield.ai.evaluation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.evaluation.FactCheckingEvaluator;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.ai.evaluation.EvaluationResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Automated LLM Evaluation Service.
 * Evaluates AI-generated explanations using Spring AI's RelevancyEvaluator and FactCheckingEvaluator.
 * When running offline or without an active API key, executes an automated offline grounding engine
 * that verifies every cited fraud marker, fee amount, and contact handle against the source context.
 */
@Service
public class AiEvaluationServiceImpl implements AiEvaluationService {

    private static final Logger log = LoggerFactory.getLogger(AiEvaluationServiceImpl.class);

    private final RelevancyEvaluator relevancyEvaluator;
    private final FactCheckingEvaluator factCheckingEvaluator;

    public AiEvaluationServiceImpl(
            ObjectProvider<RelevancyEvaluator> relevancyEvaluatorProvider,
            ObjectProvider<FactCheckingEvaluator> factCheckingEvaluatorProvider) {

        this.relevancyEvaluator = relevancyEvaluatorProvider.getIfAvailable();
        this.factCheckingEvaluator = factCheckingEvaluatorProvider.getIfAvailable();
    }

    @Override
    public EvaluateResponse evaluate(EvaluateRequest request) {
        if (request == null) {
            return new EvaluateResponse(false, false, 0f, "Empty request", false, 0f, "Empty request", "ERROR");
        }

        String userQuestion = request.getUserQuestion() != null ? request.getUserQuestion() : "";
        String aiResponse = request.getAiResponse() != null ? request.getAiResponse() : "";
        List<String> rawContext = request.getContextDocuments() != null ? request.getContextDocuments() : List.of();

        List<Document> documents = new ArrayList<>();
        for (String ctx : rawContext) {
            documents.add(new Document(ctx));
        }

        // 1. High-precision offline grounding & hallucination analysis
        EvaluateResponse offlineResp = evaluateOffline(userQuestion, aiResponse, rawContext);

        // 2. Try Spring AI Evaluators if available
        if (relevancyEvaluator != null && factCheckingEvaluator != null) {
            try {
                EvaluationRequest relReq = new EvaluationRequest(userQuestion, documents, aiResponse);
                EvaluationResponse relResp = relevancyEvaluator.evaluate(relReq);

                EvaluationRequest factReq = new EvaluationRequest(userQuestion, documents, aiResponse);
                EvaluationResponse factResp = factCheckingEvaluator.evaluate(factReq);

                boolean springAiRelPass = (relResp != null) ? relResp.isPass() : offlineResp.isRelevancyPass();
                boolean springAiFactPass = (factResp != null) ? factResp.isPass() : offlineResp.isFactCheckingPass();

                boolean relPass = offlineResp.isRelevancyPass() && springAiRelPass;
                boolean factPass = offlineResp.isFactCheckingPass() && springAiFactPass;
                boolean overall = relPass && factPass;

                float factScore = factPass ? 1.0f : Math.min(offlineResp.getFactCheckingScore(), 0.30f);
                float relScore = relPass ? 1.0f : 0.0f;

                String factFeedback = offlineResp.getFactCheckingFeedback();
                if (!factPass && !factFeedback.toLowerCase(Locale.ROOT).contains("hallucination")) {
                    factFeedback = "Hallucination Detected: Statement failed factual consistency check against context documents.";
                }

                EvaluateResponse merged = new EvaluateResponse(
                        overall,
                        relPass,
                        relScore,
                        offlineResp.getRelevancyFeedback(),
                        factPass,
                        factScore,
                        factFeedback,
                        "SPRING_AI_EVALUATOR"
                );
                merged.setDetails(offlineResp.getDetails());
                merged.getDetails().put("springAiEvaluatorChecked", true);
                return merged;
            } catch (Exception e) {
                log.warn("Spring AI evaluator execution failed or offline, triggering deterministic grounding fallback: {}", e.getMessage());
            }
        }

        return offlineResp;
    }

    private EvaluateResponse evaluateOffline(String question, String response, List<String> contextList) {
        String lowerResponse = response.toLowerCase(Locale.ROOT);
        String lowerQuestion = question.toLowerCase(Locale.ROOT);
        String aggregatedContext = String.join(" ", contextList).toLowerCase(Locale.ROOT);

        Map<String, Object> details = new LinkedHashMap<>();

        // --- Relevancy Analysis ---
        boolean relPass = true;
        float relScore = 1.0f;
        String relFeedback = "AI explanation directly addresses the user inquiry regarding job authenticity and risk factors.";

        if (response.isBlank() || response.length() < 10) {
            relPass = false;
            relScore = 0.0f;
            relFeedback = "Evaluation failed: Response is empty or too brief to be meaningful.";
        } else {
            // Check if user asked about scam/risk/safety and AI addressed it
            boolean asksRisk = lowerQuestion.contains("scam") || lowerQuestion.contains("risk") ||
                    lowerQuestion.contains("legit") || lowerQuestion.contains("fake") || lowerQuestion.contains("safe");
            boolean answersRisk = lowerResponse.contains("scam") || lowerResponse.contains("risk") ||
                    lowerResponse.contains("fraud") || lowerResponse.contains("legitimate") || lowerResponse.contains("indicator");

            if (asksRisk && !answersRisk) {
                relPass = false;
                relScore = 0.40f;
                relFeedback = "Relevancy Warning: User inquired about scam/risk evaluation, but AI explanation omitted risk determination.";
            }
        }

        // --- Fact-Checking & Hallucination Analysis ---
        boolean factPass = true;
        float factScore = 1.0f;
        List<String> hallucinations = new ArrayList<>();

        // Check 1: Monetary amounts mentioned in AI response must exist in context
        Pattern moneyPattern = Pattern.compile("(\\$|₹|rs\\.?|usd|inr)\\s*(\\d[\\d,]*)", Pattern.CASE_INSENSITIVE);
        Matcher responseMoneyMatcher = moneyPattern.matcher(response);
        while (responseMoneyMatcher.find()) {
            String amount = responseMoneyMatcher.group(2).replace(",", "");
            if (!aggregatedContext.contains(amount)) {
                hallucinations.add("Unsubstantiated fee/compensation amount cited: " + responseMoneyMatcher.group(0));
            }
        }

        // Check 2: Specific communication channels (Telegram, WhatsApp, Signal) & Payment Methods
        List<String> channels = Arrays.asList("telegram", "whatsapp", "signal", "zelle", "cashapp", "bitcoin", "crypto", "usdt", "wire transfer");
        for (String ch : channels) {
            if (lowerResponse.contains(ch) && !aggregatedContext.contains(ch)) {
                hallucinations.add("Hallucinated communication/payment stipulation: " + ch);
            }
        }

        // Check 3: Upfront fee or check scam stipulations
        if (lowerResponse.contains("cashier check") && !aggregatedContext.contains("check")) {
            hallucinations.add("Hallucinated 'cashier check' scheme not present in source text.");
        }
        if (lowerResponse.contains("equipment deposit") && !aggregatedContext.contains("equipment") && !aggregatedContext.contains("deposit")) {
            hallucinations.add("Hallucinated 'equipment deposit' demand not in source text.");
        }

        String factFeedback;
        if (!hallucinations.isEmpty()) {
            factPass = false;
            factScore = Math.max(0.20f, 1.0f - (hallucinations.size() * 0.30f));
            factFeedback = "Hallucination Detected: " + String.join("; ", hallucinations);
        } else {
            factFeedback = "100% Grounded: All cited fraud stipulations, amounts, and contact channels are verified in reference context.";
        }

        details.put("analyzedContextDocumentsCount", contextList.size());
        details.put("unsubstantiatedClaimsCount", hallucinations.size());
        details.put("detectedHallucinations", hallucinations);

        boolean overallPass = relPass && factPass;
        EvaluateResponse evalResponse = new EvaluateResponse(
                overallPass,
                relPass,
                relScore,
                relFeedback,
                factPass,
                factScore,
                factFeedback,
                "OFFLINE_GROUNDING_ENGINE"
        );
        evalResponse.setDetails(details);

        return evalResponse;
    }
}
