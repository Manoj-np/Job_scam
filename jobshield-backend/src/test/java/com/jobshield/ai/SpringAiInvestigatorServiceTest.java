package com.jobshield.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import com.jobshield.ai.dto.InvestigateRequest;
import com.jobshield.ai.dto.InvestigateResponse;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;

class SpringAiInvestigatorServiceTest {

    private JobAnalysisRepository emptyRepo() {
        return (JobAnalysisRepository) Proxy.newProxyInstance(
                JobAnalysisRepository.class.getClassLoader(),
                new Class<?>[]{JobAnalysisRepository.class},
                (proxy, method, args) -> List.of()
        );
    }

    @Test
    @DisplayName("PiiRedactionAdvisor should scrub SSN and bank digits before reaching ChatModel and ChatMemory")
    void testInvestigator_RedactsPiiAndTracksMultiTurnMemory() {
        List<String> capturedPrompts = new ArrayList<>();
        ChatModel stubModel = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                capturedPrompts.add(prompt.getContents());
                return new ChatResponse(List.of(new Generation(
                        new AssistantMessage("Never share identity numbers or pay upfront fees.")
                )));
            }
        };

        ChatMemory memory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();

        PiiRedactionAdvisor advisor = new PiiRedactionAdvisor();
        JobScamTools tools = new JobScamTools(new ScamPatternGenerator(), emptyRepo());

        SpringAiInvestigatorServiceImpl service = new SpringAiInvestigatorServiceImpl(
                ChatClient.builder(stubModel),
                memory,
                advisor,
                tools,
                "live-api-key"
        );

        InvestigateResponse turn1 = service.investigate(new InvestigateRequest(
                "sess-1",
                "Recruiter on Telegram asked for my SSN 123-45-6789 and account 123456789012."
        ));

        assertTrue(turn1.isPiiRedacted());
        assertEquals(1, turn1.getTurnCount());
        assertTrue(turn1.getEngineUsed().contains("JDBC ChatMemory"));

        String promptSentToLlm = capturedPrompts.get(0);
        assertFalse(promptSentToLlm.contains("123-45-6789"), "SSN must be redacted before LLM call");
        assertFalse(promptSentToLlm.contains("123456789012"), "Account digits must be redacted before LLM call");
        assertTrue(promptSentToLlm.contains("[REDACTED-SSN]"));
        assertTrue(promptSentToLlm.contains("[REDACTED-ACCOUNT]"));

        List<Message> storedMessages = memory.get("sess-1");
        assertTrue(storedMessages.stream().noneMatch(m -> m.getText().contains("123-45-6789")),
                "Raw SSN must not be persisted in ChatMemory");

        InvestigateResponse turn2 = service.investigate(new InvestigateRequest(
                "sess-1",
                "Now they say pay $50 registration fee."
        ));
        assertFalse(turn2.isPiiRedacted());
        assertEquals(2, turn2.getTurnCount());
        assertTrue(capturedPrompts.get(1).contains("[REDACTED-SSN]"),
                "Second turn should include sanitized Turn 1 history from ChatMemory");

        service.clearSession("sess-1");
        assertTrue(memory.get("sess-1").isEmpty());
    }

    @Test
    @DisplayName("Offline investigator fallback should retain multi-turn context in ChatMemory")
    void testInvestigator_OfflineMultiTurnMemory() {
        ChatMemory memory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(new InMemoryChatMemoryRepository())
                .maxMessages(20)
                .build();

        SpringAiInvestigatorServiceImpl service = new SpringAiInvestigatorServiceImpl(
                null,
                memory,
                new PiiRedactionAdvisor(),
                new JobScamTools(new ScamPatternGenerator(), emptyRepo()),
                ""
        );

        InvestigateResponse turn1 = service.investigate(new InvestigateRequest(
                "sess-off",
                "They contacted me on Telegram."
        ));
        assertEquals(1, turn1.getTurnCount());
        assertTrue(turn1.getReply().contains("Telegram"));

        InvestigateResponse turn2 = service.investigate(new InvestigateRequest(
                "sess-off",
                "And now they asked to deposit a check."
        ));
        assertEquals(2, turn2.getTurnCount());
        assertTrue(turn2.getReply().contains("HIGH-RISK"));
    }
}
