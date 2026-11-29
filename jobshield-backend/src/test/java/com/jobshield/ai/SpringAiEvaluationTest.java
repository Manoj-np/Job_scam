package com.jobshield.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import com.jobshield.ai.dto.EvaluateRequest;
import com.jobshield.ai.dto.EvaluateResponse;

class SpringAiEvaluationTest {

    @Test
    @DisplayName("Spring AI RelevancyEvaluator & FactCheckingEvaluator should pass grounded explanation and flag hallucination")
    void testSpringAiEvaluators_GroundedAndHallucinated() {
        ChatModel judgeModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                String content = prompt.getContents();
                // FactCheckingEvaluator checks if claims are supported by context; simulate catching "bitcoin" hallucination
                boolean hallucinated = content.contains("bitcoin") && !content.contains("Source Text BTC");
                String verdict = hallucinated ? "NO" : "YES";
                return new ChatResponse(List.of(new Generation(new AssistantMessage(verdict))));
            }
        };

        AiEvaluationServiceImpl service = new AiEvaluationServiceImpl(ChatClient.builder(judgeModel), "live-api-key");

        EvaluateResponse grounded = service.evaluate(new EvaluateRequest(
                "Urgent hiring! Pay $50 registration fee and contact @hr on Telegram.",
                "HIGH risk scam: demands an upfront registration fee and redirects to Telegram.",
                List.of()
        ));

        assertTrue(grounded.isRelevancyPassed());
        assertTrue(grounded.isFactCheckPassed());
        assertTrue(grounded.isOverallPassed());
        assertTrue(grounded.getEngineUsed().contains("RelevancyEvaluator"));

        EvaluateResponse hallucinated = service.evaluate(new EvaluateRequest(
                "Software Engineer role at Google LLC. Apply via careers.google.com.",
                "HIGH risk scam: demands bitcoin transfer on Telegram.",
                List.of()
        ));

        assertFalse(hallucinated.isFactCheckPassed());
        assertFalse(hallucinated.isOverallPassed());
    }

    @Test
    @DisplayName("Offline grounding evaluator should catch ungrounded scam markers")
    void testOfflineGroundingEvaluator_CatchesHallucination() {
        AiEvaluationServiceImpl service = new AiEvaluationServiceImpl(null, "");

        EvaluateResponse grounded = service.evaluate(new EvaluateRequest(
                "Contact on Telegram and pay registration fee.",
                "Flagged HIGH risk due to Telegram redirect and registration fee.",
                List.of()
        ));
        assertTrue(grounded.isOverallPassed());

        EvaluateResponse hallucinated = service.evaluate(new EvaluateRequest(
                "Standard Java backend role at corporate portal.",
                "HIGH risk scam requesting USDT crypto transfer and MacBook check deposit.",
                List.of()
        ));
        assertFalse(hallucinated.isFactCheckPassed());
        assertFalse(hallucinated.isOverallPassed());
        assertTrue(hallucinated.getFactCheckFeedback().contains("Potential hallucination"));
    }
}
