package com.jobshield.ai;

import java.util.List;
import java.util.Locale;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Deterministic L2-normalized n-gram & token semantic embedding fallback
 * used when Google GenAI Embedding API is unconfigured or unreachable offline.
 */
public class LocalSemanticEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSIONS = 128;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request.getInstructions();
        List<Embedding> embeddings = new java.util.ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            embeddings.add(new Embedding(embed(inputs.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return embed(document != null ? document.getText() : "");
    }

    @Override
    public float[] embed(String text) {
        float[] vec = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vec;
        }

        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9@.\\s]", " ");
        String[] tokens = normalized.trim().split("\\s+");

        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            addFeature(vec, "tok:" + token, 1.5f);
            for (int i = 0; i <= token.length() - 3; i++) {
                addFeature(vec, "tri:" + token.substring(i, i + 3), 1.0f);
            }
        }

        // Normalize to unit vector for cosine similarity
        double normSq = 0.0;
        for (float v : vec) {
            normSq += v * v;
        }
        if (normSq > 0.0) {
            float invNorm = (float) (1.0 / Math.sqrt(normSq));
            for (int i = 0; i < DIMENSIONS; i++) {
                vec[i] *= invNorm;
            }
        }
        return vec;
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private void addFeature(float[] vec, String feature, float weight) {
        int hash = feature.hashCode();
        int idx = Math.floorMod(hash, DIMENSIONS);
        float sign = ((hash & 1) == 0) ? 1.0f : -1.0f;
        vec[idx] += sign * weight;
    }
}
