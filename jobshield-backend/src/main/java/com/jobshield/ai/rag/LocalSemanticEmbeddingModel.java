package com.jobshield.ai.rag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Component;

/**
 * Deterministic local semantic embedding model.
 * Serves as an automatic fallback when Google GenAI is offline or running without an API key.
 * Produces unit-normalized 256-dimensional semantic vectors preserving cosine similarity
 * across deceptive and legitimate recruitment patterns.
 */
@Component
public class LocalSemanticEmbeddingModel implements EmbeddingModel {

    public static final int DIMENSIONS = 256;

    // High-signal scam clusters
    private static final String[] SCAM_VOCABULARY = {
        "fee", "deposit", "check", "cashier", "wire", "western union", "crypto", "bitcoin",
        "usdt", "telegram", "whatsapp", "equipment", "laptop", "insurance", "registration",
        "task", "rating", "vip", "reimbursement", "zelle", "package", "daily income",
        "no interview", "no experience", "urgent", "quick money", "security fee"
    };

    // High-signal legitimate corporate clusters
    private static final String[] LEGIT_VOCABULARY = {
        "engineering", "software", "java", "spring", "backend", "cloud", "aws", "gcp",
        "kubernetes", "docker", "microservices", "interview", "technical", "coding",
        "system design", "benefits", "equity", "annual", "bachelor", "master", "onsite",
        "recruiter", "verified", "enterprise", "healthcare", "401k"
    };

    @Override
    public float[] embed(Document document) {
        if (document == null || document.getText() == null) {
            return new float[DIMENSIONS];
        }
        return embed(document.getText());
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }

        String normalized = text.toLowerCase(Locale.ROOT);
        String[] tokens = normalized.split("[^a-zA-Z0-9_]+");
        Set<String> tokenSet = new HashSet<>(Arrays.asList(tokens));

        // 1. Scam vocabulary projection (indices 0..63)
        for (int i = 0; i < SCAM_VOCABULARY.length; i++) {
            String term = SCAM_VOCABULARY[i];
            int idx = i % 64;
            if (normalized.contains(term)) {
                vector[idx] += 3.5f;
            }
        }

        // 2. Legitimate vocabulary projection (indices 64..127)
        for (int i = 0; i < LEGIT_VOCABULARY.length; i++) {
            String term = LEGIT_VOCABULARY[i];
            int idx = 64 + (i % 64);
            if (normalized.contains(term)) {
                vector[idx] += 3.0f;
            }
        }

        // 3. Open vocabulary hash projection (indices 128..255)
        for (String token : tokenSet) {
            if (token.length() >= 3) {
                int hash = Math.abs(token.hashCode());
                int idx = 128 + (hash % 128);
                vector[idx] += 1.0f;

                // Substring 3-gram feature hashing for typo and inflection tolerance
                for (int j = 0; j <= token.length() - 3; j++) {
                    int subHash = Math.abs(token.substring(j, j + 3).hashCode());
                    int subIdx = 128 + (subHash % 128);
                    vector[subIdx] += 0.35f;
                }
            }
        }

        // L2 unit normalization for cosine similarity
        double sumSquares = 0.0;
        for (float v : vector) {
            sumSquares += v * v;
        }

        if (sumSquares > 0.0) {
            float norm = (float) Math.sqrt(sumSquares);
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= norm;
            }
        }

        return vector;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new ArrayList<>();
        List<String> instructions = request.getInstructions();
        for (int i = 0; i < instructions.size(); i++) {
            float[] vec = embed(instructions.get(i));
            embeddings.add(new Embedding(vec, i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }
}
