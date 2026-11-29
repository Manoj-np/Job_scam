package com.jobshield.ai;

import java.util.List;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;

/**
 * Spring AI Tool definitions exposing JobShield's deterministic scam pattern extractor
 * and historical fraud database to the LLM via function/tool calling.
 */
@Component
public class JobScamTools {

    private final ScamPatternGenerator scamPatternGenerator;
    private final JobAnalysisRepository jobAnalysisRepository;

    public JobScamTools(ScamPatternGenerator scamPatternGenerator,
                        JobAnalysisRepository jobAnalysisRepository) {
        this.scamPatternGenerator = scamPatternGenerator;
        this.jobAnalysisRepository = jobAnalysisRepository;
    }

    @Tool(description = "Extract JobShield fraud pattern tags (e.g., FEE, TELEGRAM, WHATSAPP, URGENT, IMMEDIATE, HIGH_SALARY) from a job description or recruiter message.")
    public String extractScamPatternTags(
            @ToolParam(description = "Raw job posting text or recruiter message to inspect") String text) {
        String tags = scamPatternGenerator.generate(text);
        return tags.isBlank() ? "NONE" : tags;
    }

    @Tool(description = "Look up previous JobShield fraud scan records in the database for a company name.")
    public String lookupCompanyFraudHistory(
            @ToolParam(description = "Company name to search in JobShield scan history") String companyName) {
        if (companyName == null || companyName.isBlank()) {
            return "No company name provided.";
        }

        List<JobAnalysis> matches = jobAnalysisRepository.findByCompanyNameContainingIgnoreCase(companyName.trim());
        if (matches.isEmpty()) {
            return "No prior scan records found for '" + companyName + "'.";
        }

        int maxScore = matches.stream()
                .mapToInt(a -> a.getRiskScore() != null ? a.getRiskScore() : 0)
                .max()
                .orElse(0);
        long highRiskCount = matches.stream()
                .filter(a -> "HIGH".equalsIgnoreCase(a.getRiskLevel()))
                .count();

        return String.format(
                "Found %d prior scan(s) for '%s': highest risk score=%d/100, high-risk reports=%d.",
                matches.size(), companyName, maxScore, highRiskCount
        );
    }
}
