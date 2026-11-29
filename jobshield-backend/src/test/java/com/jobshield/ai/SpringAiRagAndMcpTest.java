package com.jobshield.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;

import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;

class SpringAiRagAndMcpTest {

    @Test
    @DisplayName("SimpleVectorStore RAG should retrieve semantically similar paraphrased scam postings")
    void testSemanticRagVectorStoreSearch() {
        VectorStore vectorStore = SimpleVectorStore.builder(new LocalSemanticEmbeddingModel()).build();
        ScamSimilarityEngine engine = new ScamSimilarityEngine(vectorStore);

        JobAnalysis historicalScam = new JobAnalysis();
        historicalScam.setAnalysisId(101L);
        historicalScam.setCompanyName("Apex Global Staffing");
        historicalScam.setJobTitle("Remote Data Entry Clerk");
        historicalScam.setRiskScore(90);
        historicalScam.setRiskLevel("HIGH");
        historicalScam.setAiReason("Fake equipment check deposit and Telegram interview redirect.");
        historicalScam.setJobDescription("Interview on Telegram. Deposit company check and wire money for laptop onboarding equipment.");

        engine.indexJobAnalysis(historicalScam);

        List<Document> matches = engine.findSemanticMatches(
                "Telegram onboarding laptop equipment check deposit wire money", 3, 0.20);

        assertFalse(matches.isEmpty(), "Expected VectorStore RAG to find semantically related scam");
        assertEquals("Apex Global Staffing", matches.get(0).getMetadata().get("companyName"));
        assertTrue(engine.calculateSemanticScorePercent(matches.get(0)) > 20.0);
    }

    @Test
    @DisplayName("MCP ToolCallbackProvider should expose JobShield scan and RAG tools")
    void testMcpToolsExposure() {
        VectorStore vectorStore = SimpleVectorStore.builder(new LocalSemanticEmbeddingModel()).build();
        ScamSimilarityEngine engine = new ScamSimilarityEngine(vectorStore);

        JobAnalysis historical = new JobAnalysis();
        historical.setAnalysisId(202L);
        historical.setCompanyName("FastTrack Media");
        historical.setJobTitle("Social Media Rating Agent");
        historical.setRiskScore(92);
        historical.setRiskLevel("HIGH");
        historical.setJobDescription("Deposit USDT security balance on WhatsApp to unlock VIP review tasks.");
        engine.indexJobAnalysis(historical);

        GeminiService geminiService = new GeminiServiceImpl((ChatClient) null, "");
        JobShieldMcpTools mcpTools = new JobShieldMcpTools(geminiService, new ScamPatternGenerator(), engine);

        MethodToolCallbackProvider provider = MethodToolCallbackProvider.builder()
                .toolObjects(mcpTools)
                .build();

        ToolCallback[] callbacks = provider.getToolCallbacks();
        assertEquals(2, callbacks.length);

        String scanOutput = mcpTools.scanJobPostingForScam(
                "FakeCorp", "Assistant", "Send registration fee of $100 and contact on Telegram.");
        assertTrue(scanOutput.contains("HIGH"));
        assertTrue(scanOutput.contains("FEE|TELEGRAM"));

        String ragOutput = mcpTools.searchSimilarScamCampaigns("USDT deposit WhatsApp VIP tasks");
        assertTrue(ragOutput.contains("FastTrack Media"));
    }
}
