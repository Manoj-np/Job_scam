package com.jobshield.ai;

import java.util.regex.Pattern;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

/**
 * Custom Spring AI CallAdvisor that intercepts prompts before ChatMemory persistence
 * and before LLM dispatch to redact sensitive candidate PII (SSNs and bank/card numbers).
 */
@Component
public class PiiRedactionAdvisor implements CallAdvisor {

    private static final Pattern SSN_PATTERN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern ACCOUNT_OR_CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]?){10,16}\\b");

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        Prompt originalPrompt = request.prompt();
        Prompt sanitizedPrompt = originalPrompt.augmentUserMessage(userMessage -> {
            String sanitized = redact(userMessage.getText());
            return userMessage.mutate().text(sanitized).build();
        });

        ChatClientRequest updatedRequest = request.mutate()
                .prompt(sanitizedPrompt)
                .build();

        return chain.nextCall(updatedRequest);
    }

    public String redact(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        String result = SSN_PATTERN.matcher(input).replaceAll("[REDACTED-SSN]");
        return ACCOUNT_OR_CARD_PATTERN.matcher(result).replaceAll("[REDACTED-ACCOUNT]");
    }

    public boolean containsSensitivePii(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        return SSN_PATTERN.matcher(input).find() || ACCOUNT_OR_CARD_PATTERN.matcher(input).find();
    }

    @Override
    public String getName() {
        return "PiiRedactionAdvisor";
    }

    @Override
    public int getOrder() {
        // Run before MessageChatMemoryAdvisor so raw PII is never stored in memory
        return Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER - 100;
    }
}
