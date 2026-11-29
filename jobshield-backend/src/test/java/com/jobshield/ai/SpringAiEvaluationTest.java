package com.jobshield.ai;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.jobshield.ai.evaluation.AiEvaluationService;
import com.jobshield.ai.evaluation.EvaluateRequest;
import com.jobshield.ai.evaluation.EvaluateResponse;

@SpringBootTest
class SpringAiEvaluationTest {

    @Autowired
    private AiEvaluationService evaluationService;

    @Test
    void testOfflineGroundingEvaluatorPass() {
        EvaluateRequest request = new EvaluateRequest(
                "Is this job posting an advance-fee fraud?",
                "This posting is HIGH risk because the recruiter demands a $150 refundable equipment fee via Telegram.",
                List.of("Urgently hiring data entry. Candidates must deposit a $150 refundable equipment fee. Contact @recruiter on Telegram.")
        );

        EvaluateResponse response = evaluationService.evaluate(request);

        Assertions.assertNotNull(response);
        Assertions.assertTrue(response.isOverallPass(), "Accurate grounded explanation must pass overall");
        Assertions.assertTrue(response.isRelevancyPass(), "Must pass relevancy check");
        Assertions.assertTrue(response.isFactCheckingPass(), "Must pass fact-checking check");
        Assertions.assertEquals(1.0f, response.getFactCheckingScore(), 0.01f);
    }

    @Test
    void testOfflineGroundingEvaluatorCatchesHallucination() {
        EvaluateRequest request = new EvaluateRequest(
                "Is this job legitimate?",
                "This job is fraudulent because the recruiter asks for a $5000 wire transfer and Bitcoin payment.",
                List.of("Google is seeking a Senior Java Engineer. Apply officially via careers.google.com. No fees required.")
        );

        EvaluateResponse response = evaluationService.evaluate(request);

        Assertions.assertNotNull(response);
        Assertions.assertFalse(response.isFactCheckingPass(), "Must fail fact-checking when citing ungrounded Bitcoin amounts");
        Assertions.assertFalse(response.isOverallPass(), "Overall evaluation must fail on hallucination");
        Assertions.assertTrue(response.getFactCheckingFeedback().toLowerCase().contains("hallucination"),
                "Feedback should explicitly mention hallucination");
    }

    @Test
    void testRelevancyEvaluatorCatchesOffTopicResponse() {
        EvaluateRequest request = new EvaluateRequest(
                "Is this job posting a scam?",
                "The weather in Bengaluru is currently sunny and 24 degrees Celsius.",
                List.of("Apex Global Staffing requires a $200 deposit.")
        );

        EvaluateResponse response = evaluationService.evaluate(request);

        Assertions.assertNotNull(response);
        Assertions.assertFalse(response.isRelevancyPass(), "Off-topic response must fail relevancy");
        Assertions.assertFalse(response.isOverallPass(), "Off-topic response must fail overall");
    }
}
