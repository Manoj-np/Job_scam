package com.jobshield.ai;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import com.jobshield.ai.dto.AiAnalysisResult;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;

/**
 * MCP-exposed Spring AI Tools allowing external AI clients (Claude Desktop, Cursor, IDE agents)
 * to invoke JobShield's scam detector and semantic vector search over the Model Context Protocol.
 */
@Component
public class JobShieldMcpTools {

    private final GeminiService geminiService;
    private final ScamPatternGenerator scamPatternGenerator;
    private final ScamSimilarityEngine scamSimilarityEngine;

    public JobShieldMcpTools(@Lazy GeminiService geminiService,
                             ScamPatternGenerator scamPatternGenerator,
                             ScamSimilarityEngine scamSimilarityEngine) {
        this.geminiService = geminiService;
        this.scamPatternGenerator = scamPatternGenerator;
        this.scamSimilarityEngine = scamSimilarityEngine;
    }

    @Tool(description = "Analyze a job posting or recruiter offer for employment fraud risk (0-100 score, risk level, red flags, and extracted scam tags).")
    public String scanJobPostingForScam(
            @ToolParam(description = "Company name mentioned in the job post") String companyName,
            @ToolParam(description = "Job title or role") String jobTitle,
            @ToolParam(description = "Full job description or recruiter message text") String jobDescription) {
        AiAnalysisResult result = geminiService.analyzeJob(jobDescription);
        String pattern = scamPatternGenerator.generate(jobDescription);
        return String.format(
                "Company: %s | Role: %s | Risk Score: %d/100 (%s) | Pattern Tags: %s | Reason: %s",
                companyName != null ? companyName : "Unknown",
                jobTitle != null ? jobTitle : "Unknown",
                result.getRiskScore(),
                result.getRiskLevel(),
                pattern.isBlank() ? "NONE" : pattern,
                result.getReason()
        );
    }

    @Tool(description = "Search JobShield's VectorStore using semantic RAG similarity for paraphrased historical scam campaigns matching a query.")
    public String searchSimilarScamCampaigns(
            @ToolParam(description = "Suspicious job snippet or scam phrase to search semantically") String query) {
        List<Document> matches = scamSimilarityEngine.findSemanticMatches(query, 3, 0.35);
        if (matches.isEmpty()) {
            return "No semantically similar scam records found in the VectorStore.";
        }
        return matches.stream()
                .map(doc -> String.format("- [Score %.1f%%] %s (%s): %s",
                        scamSimilarityEngine.calculateSemanticScorePercent(doc),
                        doc.getMetadata().getOrDefault("companyName", "Unknown"),
                        doc.getMetadata().getOrDefault("riskLevel", "UNKNOWN"),
                        doc.getText()))
                .collect(Collectors.joining("\n"));
    }
}
