package com.jobshield.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import com.jobshield.ai.dto.CopilotRequest;
import com.jobshield.ai.dto.CopilotResponse;
import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;

class SpringAiCopilotServiceTest {

    private JobAnalysisRepository stubRepository(List<JobAnalysis> analyses) {
        return (JobAnalysisRepository) Proxy.newProxyInstance(
                JobAnalysisRepository.class.getClassLoader(),
                new Class<?>[]{JobAnalysisRepository.class},
                (proxy, method, args) -> {
                    if ("findByCompanyNameContainingIgnoreCase".equals(method.getName())) {
                        return analyses;
                    }
                    return null;
                }
        );
    }

    @Test
    @DisplayName("JobScamTools should extract pattern tags and summarize company history")
    void testJobScamTools() {
        JobAnalysis prior = new JobAnalysis();
        prior.setCompanyName("Apex Global Staffing");
        prior.setRiskScore(90);
        prior.setRiskLevel("HIGH");

        JobScamTools tools = new JobScamTools(new ScamPatternGenerator(), stubRepository(List.of(prior)));

        String tags = tools.extractScamPatternTags("Urgent! Pay registration fee and contact on Telegram.");
        assertEquals("FEE|TELEGRAM|URGENT", tags);

        String history = tools.lookupCompanyFraudHistory("Apex Global");
        assertTrue(history.contains("Found 1 prior scan(s)"));
        assertTrue(history.contains("90/100"));
        assertTrue(history.contains("high-risk reports=1"));
    }

    @Test
    @DisplayName("SpringAiCopilotService should return Spring AI ChatClient structured output when configured")
    void testCopilot_SpringAiChatClient() {
        JobScamTools tools = new JobScamTools(new ScamPatternGenerator(), stubRepository(List.of()));

        ChatModel stubModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                String json = """
                        {
                          "verdict": "Likely advance-fee check scam.",
                          "riskLevel": "HIGH",
                          "confidenceScore": 94,
                          "redFlags": ["Mailed cashier check for equipment", "Telegram-only interview"],
                          "verificationSteps": ["Check official careers site", "Refuse check deposit", "Verify corporate email"],
                          "safeReplyDraft": "Please send the official corporate portal link."
                        }
                        """;
                return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
            }
        };

        SpringAiCopilotServiceImpl service = new SpringAiCopilotServiceImpl(
                ChatClient.create(stubModel),
                tools,
                "live-api-key"
        );

        CopilotResponse response = service.advise(new CopilotRequest(
                "Recruiter on Telegram wants me to deposit a check for equipment.",
                "Apex Global"
        ));

        assertEquals("HIGH", response.getRiskLevel());
        assertEquals(94, response.getConfidenceScore());
        assertTrue(response.getEngineUsed().contains("Spring AI 2.0 ChatClient"));
        assertTrue(response.getMatchedPatterns().contains("TELEGRAM"));
        assertEquals(2, response.getRedFlags().size());
    }

    @Test
    @DisplayName("Offline Copilot fallback should still use JobScamTools when API key is missing")
    void testCopilot_OfflineFallbackUsesTools() {
        JobAnalysis prior = new JobAnalysis();
        prior.setCompanyName("Apex Global");
        prior.setRiskScore(88);
        prior.setRiskLevel("HIGH");

        JobScamTools tools = new JobScamTools(new ScamPatternGenerator(), stubRepository(List.of(prior)));
        SpringAiCopilotServiceImpl service = new SpringAiCopilotServiceImpl((ChatClient) null, tools, "");

        CopilotResponse response = service.advise(new CopilotRequest(
                "Urgent job! Contact Telegram and pay registration fee.",
                "Apex Global"
        ));

        assertEquals("HIGH", response.getRiskLevel());
        assertTrue(response.getConfidenceScore() >= 85);
        assertTrue(response.getMatchedPatterns().contains("FEE"));
        assertTrue(response.getMatchedPatterns().contains("TELEGRAM"));
        assertTrue(response.getEngineUsed().contains("Offline Heuristic Copilot"));
        assertFalse(response.getSafeReplyDraft().isBlank());
    }
}
