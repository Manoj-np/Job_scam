package com.jobshield.ai;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.jobshield.ai.investigator.SpringAiInvestigatorService;
import com.jobshield.ai.mcp.JobShieldMcpTools;
import com.jobshield.ai.rag.LocalSemanticEmbeddingModel;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;

@SpringBootTest
class SpringAiRagAndMcpTest {

    @Autowired
    private VectorStore vectorStore;

    @Autowired
    private LocalSemanticEmbeddingModel embeddingModel;

    @Autowired
    private MethodToolCallbackProvider toolCallbackProvider;

    @Autowired
    private JobShieldMcpTools mcpTools;

    @Autowired
    private SpringAiInvestigatorService investigatorService;

    @Autowired
    private ScamSimilarityEngine similarityEngine;

    @Test
    void testSimpleVectorStoreRagIndexingAndSearch() {
        Document testDoc = new Document(
                "Urgent hiring! Earn $60/hr. Deposit $200 equipment check and wire funds to vendor via Telegram @fraud_test",
                Map.of("companyName", "Shadow Logistics", "riskLevel", "HIGH", "riskScore", 95)
        );

        vectorStore.add(List.of(testDoc));

        List<Document> results = vectorStore.similaritySearch(
                SearchRequest.builder().query("equipment cashier check wire telegram").topK(3).build()
        );

        Assertions.assertFalse(results.isEmpty(), "Vector search should return relevant documents");
        boolean foundShadow = results.stream().anyMatch(d -> "Shadow Logistics".equals(d.getMetadata().get("companyName")));
        Assertions.assertTrue(foundShadow, "Search should match the indexed scam listing");
    }

    @Test
    void testLocalSemanticEmbeddingCosineSimilarity() {
        String scamText1 = "Earn $50/hr work from home. Send refundable laptop fee of $150 via Telegram @recruiter";
        String scamText2 = "Remote virtual assistant. Deposit check and wire equipment money on Telegram @cashier";
        String legitText = "Google Cloud Senior Java Developer. Spring Boot microservices, Kubernetes, 401k benefits.";

        double scamVsScam = similarityEngine.calculateSemanticSimilarity(scamText1, scamText2);
        double scamVsLegit = similarityEngine.calculateSemanticSimilarity(scamText1, legitText);

        Assertions.assertTrue(scamVsScam > scamVsLegit,
                "Semantic cosine similarity between two scam postings (" + scamVsScam +
                ") must be higher than scam vs legitimate role (" + scamVsLegit + ")");
    }

    @Test
    void testMcpMethodToolCallbackProvider() {
        ToolCallback[] callbacks = toolCallbackProvider.getToolCallbacks();
        Assertions.assertNotNull(callbacks);
        Assertions.assertTrue(callbacks.length >= 4, "Should register at least 4 MCP tools");

        List<String> toolNames = java.util.Arrays.stream(callbacks)
                .map(cb -> cb.getToolDefinition().name())
                .toList();

        Assertions.assertTrue(toolNames.contains("scanJobPostingForScam"));
        Assertions.assertTrue(toolNames.contains("searchSimilarScamCampaigns"));
        Assertions.assertTrue(toolNames.contains("extractScamPatternTags"));
        Assertions.assertTrue(toolNames.contains("lookupCompanyFraudHistory"));

        // Direct tool invocation test
        Map<String, Object> scanResult = mcpTools.scanJobPostingForScam(
                "Pay $100 registration fee before interview. Contact on WhatsApp.",
                "Apex Scams",
                "Data Entry"
        );
        Assertions.assertEquals("HIGH", scanResult.get("riskLevel"));
    }

    @Test
    void testChatMemoryThreadScopingAndInvestigation() {
        String reply = investigatorService.investigate("test-session-123", "Is Apex Global Staffing safe?", "tester@jobshield.com");
        Assertions.assertNotNull(reply);
        Assertions.assertFalse(reply.isBlank());

        List<String> sessions = investigatorService.getSessionsForUser("tester@jobshield.com");
        Assertions.assertNotNull(sessions);
    }
}
