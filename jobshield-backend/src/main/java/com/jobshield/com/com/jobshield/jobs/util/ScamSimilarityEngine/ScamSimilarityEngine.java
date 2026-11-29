package com.jobshield.jobs.util.ScamSimilarityEngine;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.jobshield.jobs.entity.JobAnalysis;

/**
 * Hybrid Scam Similarity Engine combining deterministic pattern-tag Jaccard overlap
 * with Spring AI VectorStore semantic cosine similarity to catch paraphrased scams.
 */
@Component
public class ScamSimilarityEngine {

    private final VectorStore vectorStore;

    public ScamSimilarityEngine() {
        this.vectorStore = null;
    }

    @Autowired
    public ScamSimilarityEngine(@Autowired(required = false) VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public double calculateSimilarity(String p1, String p2) {
        if (p1 == null || p2 == null || p1.isBlank() || p2.isBlank()) {
            return 0;
        }

        Set<String> first = new HashSet<>();
        for (String token : p1.split("\\|")) {
            if (!token.isBlank()) {
                first.add(token.trim());
            }
        }

        Set<String> second = new HashSet<>();
        for (String token : p2.split("\\|")) {
            if (!token.isBlank()) {
                second.add(token.trim());
            }
        }

        if (first.isEmpty() || second.isEmpty()) {
            return 0;
        }

        Set<String> common = new HashSet<>(first);
        common.retainAll(second);

        Set<String> total = new HashSet<>(first);
        total.addAll(second);

        if (total.isEmpty()) {
            return 0;
        }

        return (common.size() * 100.0) / total.size();
    }

    public void indexJobAnalysis(JobAnalysis analysis) {
        if (vectorStore == null || analysis == null || analysis.getJobDescription() == null
                || analysis.getJobDescription().isBlank()) {
            return;
        }

        String id = analysis.getAnalysisId() != null
                ? "job-" + analysis.getAnalysisId()
                : "job-" + Math.abs((analysis.getCompanyName() + ":" + analysis.getJobTitle()).hashCode());

        Map<String, Object> metadata = new HashMap<>();
        if (analysis.getAnalysisId() != null) {
            metadata.put("analysisId", String.valueOf(analysis.getAnalysisId()));
        }
        metadata.put("companyName", analysis.getCompanyName() != null ? analysis.getCompanyName() : "Unknown");
        metadata.put("jobTitle", analysis.getJobTitle() != null ? analysis.getJobTitle() : "Unknown");
        metadata.put("riskScore", analysis.getRiskScore() != null ? analysis.getRiskScore() : 0);
        metadata.put("riskLevel", analysis.getRiskLevel() != null ? analysis.getRiskLevel() : "UNKNOWN");
        if (analysis.getCampaign() != null) {
            try {
                String code = analysis.getCampaign().getCampaignCode();
                if (code != null) {
                    metadata.put("campaignCode", code);
                }
            } catch (RuntimeException ignored) {
                // Ignore uninitialized lazy proxy when called outside an active JPA session
            }
        }

        String content = String.format(
                "Company: %s | Role: %s | Risk: %s (%d/100) | Summary: %s | Description: %s",
                metadata.get("companyName"),
                metadata.get("jobTitle"),
                metadata.get("riskLevel"),
                metadata.get("riskScore"),
                analysis.getAiReason() != null ? analysis.getAiReason() : "",
                analysis.getJobDescription()
        );

        vectorStore.add(List.of(new Document(id, content, metadata)));
    }

    public List<Document> findSemanticMatches(String queryText, int topK, double similarityThreshold) {
        if (vectorStore == null || queryText == null || queryText.isBlank()) {
            return List.of();
        }
        SearchRequest searchRequest = SearchRequest.builder()
                .query(queryText)
                .topK(Math.max(1, topK))
                .similarityThreshold(similarityThreshold)
                .build();
        return vectorStore.similaritySearch(searchRequest);
    }

    public double calculateSemanticScorePercent(Document doc) {
        if (doc == null || doc.getScore() == null) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(100.0, doc.getScore() * 100.0));
    }
}
