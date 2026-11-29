package com.jobshield.jobs;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;

class ScamSimilarityAndPatternTest {

    private final ScamPatternGenerator patternGenerator = new ScamPatternGenerator();
    private final ScamSimilarityEngine similarityEngine = new ScamSimilarityEngine();

    @Test
    @DisplayName("Should return empty pattern for null or clean job text")
    void testPatternGenerator_NullAndClean() {
        assertEquals("", patternGenerator.generate(null));
        assertEquals("", patternGenerator.generate("   "));
        assertEquals("", patternGenerator.generate("Java Software Engineer building backend APIs."));
    }

    @Test
    @DisplayName("Should extract normalized scam pattern tags")
    void testPatternGenerator_ScamTags() {
        String pattern = patternGenerator.generate(
                "Urgent hiring! Contact on Telegram and pay registration fee immediately.");

        assertEquals("FEE|TELEGRAM|URGENT|IMMEDIATE", pattern);
    }

    @Test
    @DisplayName("Blank or empty patterns must return 0 similarity instead of false 100% match")
    void testSimilarityEngine_BlankPatternsReturnZero() {
        assertEquals(0.0, similarityEngine.calculateSimilarity("", ""));
        assertEquals(0.0, similarityEngine.calculateSimilarity("   ", "FEE|TELEGRAM"));
        assertEquals(0.0, similarityEngine.calculateSimilarity(null, "FEE"));
    }

    @Test
    @DisplayName("Should compute Jaccard overlap percentage for scam patterns")
    void testSimilarityEngine_JaccardOverlap() {
        double similarity = similarityEngine.calculateSimilarity("FEE|TELEGRAM|URGENT", "FEE|TELEGRAM|WHATSAPP");
        // Common = {FEE, TELEGRAM} (2), Union = {FEE, TELEGRAM, URGENT, WHATSAPP} (4) -> 50%
        assertEquals(50.0, similarity, 0.01);
    }
}
