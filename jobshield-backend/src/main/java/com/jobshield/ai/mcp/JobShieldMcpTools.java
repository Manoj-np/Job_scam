package com.jobshield.ai.mcp;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

import com.jobshield.ai.GeminiService;
import com.jobshield.ai.dto.AiAnalysisResult;
import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;

/**
 * Model Context Protocol (MCP) Tool definitions for JobShield.
 * Exposes core anti-fraud capabilities over standard MCP SSE transport
 * so IDE agents (Cursor, Windsurf), Claude Desktop, and autonomous agents
 * can directly invoke JobShield detection tools.
 */
@Component
public class JobShieldMcpTools {

    private static final Logger log = LoggerFactory.getLogger(JobShieldMcpTools.class);

    private final GeminiService geminiService;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final ScamPatternGenerator scamPatternGenerator;
    private final VectorStore vectorStore;

    public JobShieldMcpTools(
            GeminiService geminiService,
            JobAnalysisRepository jobAnalysisRepository,
            ScamPatternGenerator scamPatternGenerator,
            VectorStore vectorStore) {

        this.geminiService = geminiService;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.scamPatternGenerator = scamPatternGenerator;
        this.vectorStore = vectorStore;
    }

    @Tool(name = "scanJobPostingForScam", description = "Analyzes a job posting description to detect advance-fee fraud, check traps, and calculate a 0-100 risk score.")
    public Map<String, Object> scanJobPostingForScam(
            @ToolParam(description = "Full text of the job advertisement, offer letter, or recruiter message") String jobDescription,
            @ToolParam(description = "Optional name of the advertised hiring organization") String companyName,
            @ToolParam(description = "Optional title of the position") String jobTitle) {

        log.info("MCP Tool [scanJobPostingForScam] invoked for company: {}", companyName);

        AiAnalysisResult aiResult = geminiService.analyzeJob(jobDescription);
        String pattern = scamPatternGenerator.generate(jobDescription);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("riskScore", aiResult.getRiskScore());
        response.put("riskLevel", aiResult.getRiskLevel());
        response.put("reason", aiResult.getReason());
        response.put("patternTags", Arrays.asList(pattern.split("\\|")));
        response.put("companyName", companyName != null ? companyName : "Unspecified");
        response.put("jobTitle", jobTitle != null ? jobTitle : "Unspecified");

        return response;
    }

    @Tool(name = "searchSimilarScamCampaigns", description = "Performs semantic vector search against indexed scam campaigns to identify coordinated recruitment syndicates.")
    public List<Map<String, Object>> searchSimilarScamCampaigns(
            @ToolParam(description = "Job description snippet, suspicious email text, or inquiry string") String query) {

        log.info("MCP Tool [searchSimilarScamCampaigns] searching for: {}", query);

        List<Document> matchedDocs = vectorStore.similaritySearch(
                SearchRequest.builder().query(query).topK(4).build()
        );

        List<Map<String, Object>> results = new ArrayList<>();
        for (Document doc : matchedDocs) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("matchedSnippet", doc.getText().length() > 180 ? doc.getText().substring(0, 180) + "..." : doc.getText());
            item.put("companyName", doc.getMetadata().getOrDefault("companyName", "Unknown"));
            item.put("jobTitle", doc.getMetadata().getOrDefault("jobTitle", "Unknown"));
            item.put("riskScore", doc.getMetadata().getOrDefault("riskScore", 0));
            item.put("riskLevel", doc.getMetadata().getOrDefault("riskLevel", "UNKNOWN"));
            item.put("campaignCode", doc.getMetadata().getOrDefault("campaignCode", "NONE"));
            results.add(item);
        }

        return results;
    }

    @Tool(name = "extractScamPatternTags", description = "Generates normalized heuristic fraud indicator tags from job text (e.g., UPFRONT_FEE, TELEGRAM_CONTACT).")
    public List<String> extractScamPatternTags(
            @ToolParam(description = "Raw text of the job description or offer stipulations") String text) {

        String pattern = scamPatternGenerator.generate(text);
        if (pattern == null || pattern.isBlank()) {
            return List.of("NO_CRITICAL_PATTERNS_DETECTED");
        }

        return Arrays.stream(pattern.split("\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    @Tool(name = "lookupCompanyFraudHistory", description = "Checks past fraud complaints, known shell company aliases, and incident reports for a hiring firm.")
    public Map<String, Object> lookupCompanyFraudHistory(
            @ToolParam(description = "Exact or partial name of the company to query") String companyName) {

        log.info("MCP Tool [lookupCompanyFraudHistory] checking company: {}", companyName);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("queryCompanyName", companyName);

        List<JobAnalysis> matches = jobAnalysisRepository.findByCompanyNameContainingIgnoreCase(companyName);

        if (matches == null || matches.isEmpty()) {
            result.put("priorReportsFound", 0);
            result.put("status", "NO_PRIOR_COMPLAINTS");
            result.put("summary", "No confirmed fraud complaints recorded under this entity name in JobShield telemetry.");
            result.put("riskAssessment", "UNVERIFIED_NEW_ENTITY");
            return result;
        }

        int maxRisk = matches.stream().mapToInt(JobAnalysis::getRiskScore).max().orElse(0);
        long highRiskCount = matches.stream().filter(m -> "HIGH".equalsIgnoreCase(m.getRiskLevel())).count();

        List<String> relatedTitles = matches.stream()
                .map(JobAnalysis::getJobTitle)
                .distinct()
                .limit(5)
                .collect(Collectors.toList());

        result.put("priorReportsFound", matches.size());
        result.put("highRiskIncidents", highRiskCount);
        result.put("peakRiskScoreRecorded", maxRisk);
        result.put("associatedRoles", relatedTitles);
        result.put("status", maxRisk >= 75 ? "ACTIVE_FRAUD_ALERTS_PRESENT" : "LOW_RISK_RECORDS");
        result.put("latestAiReason", matches.get(matches.size() - 1).getAiReason());

        return result;
    }
}
