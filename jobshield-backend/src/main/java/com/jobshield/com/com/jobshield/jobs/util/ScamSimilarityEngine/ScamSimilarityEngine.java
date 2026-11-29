package com.jobshield.jobs.util.ScamSimilarityEngine;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Hybrid Scam Similarity Engine:
 * Combines exact Jaccard token tag similarity with dense semantic cosine vector search
 * using Spring AI's VectorStore and EmbeddingModel.
 */
@Component
public class ScamSimilarityEngine {

    private static final Logger log = LoggerFactory.getLogger(ScamSimilarityEngine.class);

    private final VectorStore vectorStore;
    private final EmbeddingModel embeddingModel;

    public ScamSimilarityEngine(
            ObjectProvider<VectorStore> vectorStoreProvider,
            ObjectProvider<EmbeddingModel> embeddingModelProvider) {

        this.vectorStore = vectorStoreProvider.getIfAvailable();
        this.embeddingModel = embeddingModelProvider.getIfAvailable();
    }

    /**
     * Exact heuristic pattern tag overlap using Jaccard index (0.0 to 100.0).
     */
    public double calculateSimilarity(String p1, String p2) {
        if (p1 == null || p2 == null) {
            return 0;
        }

        Set<String> first = new HashSet<>(Arrays.asList(p1.split("\\|")));
        Set<String> second = new HashSet<>(Arrays.asList(p2.split("\\|")));

        Set<String> common = new HashSet<>(first);
        common.retainAll(second);

        Set<String> total = new HashSet<>(first);
        total.addAll(second);

        if (total.isEmpty()) {
            return 0;
        }

        return (common.size() * 100.0) / total.size();
    }

    /**
     * Dense semantic cosine similarity using Spring AI embeddings (0.0 to 100.0).
     */
    public double calculateSemanticSimilarity(String text1, String text2) {
        if (text1 == null || text2 == null || text1.isBlank() || text2.isBlank()) {
            return 0.0;
        }

        if (embeddingModel != null) {
            try {
                float[] v1 = embeddingModel.embed(text1);
                float[] v2 = embeddingModel.embed(text2);
                return cosineSimilarity(v1, v2) * 100.0;
            } catch (Exception e) {
                log.warn("Semantic vector similarity computation failed: {}", e.getMessage());
            }
        }

        // Fallback Jaccard token overlap
        return calculateSimilarity(text1, text2);
    }

    /**
     * Search semantically similar fraud postings in VectorStore.
     */
    public List<Document> searchSemanticMatches(String query, int topK) {
        if (vectorStore != null && query != null && !query.isBlank()) {
            try {
                return vectorStore.similaritySearch(
                        SearchRequest.builder().query(query).topK(topK).build()
                );
            } catch (Exception e) {
                log.warn("VectorStore similaritySearch error: {}", e.getMessage());
            }
        }
        return Collections.emptyList();
    }

    private double cosineSimilarity(float[] v1, float[] v2) {
        if (v1 == null || v2 == null || v1.length != v2.length) {
            return 0.0;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < v1.length; i++) {
            dotProduct += v1[i] * v2[i];
            normA += v1[i] * v1[i];
            normB += v2[i] * v2[i];
        }

        if (normA <= 0.0 || normB <= 0.0) {
            return 0.0;
        }

        double similarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        return Math.max(0.0, Math.min(1.0, similarity));
    }
}
