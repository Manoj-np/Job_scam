package com.jobshield.ai;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jobshield.ai.dto.AiAnalysisResult;
import com.jobshield.ai.dto.CopilotRequest;
import com.jobshield.ai.dto.CopilotResponse;
import com.jobshield.ai.dto.EvaluateRequest;
import com.jobshield.ai.dto.EvaluateResponse;
import com.jobshield.ai.dto.InvestigateRequest;
import com.jobshield.ai.dto.InvestigateResponse;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;

import jakarta.validation.Valid;

@RestController
public class AiTestController {

    private final GeminiService geminiService;
    private final SpringAiCopilotService copilotService;
    private final SpringAiInvestigatorService investigatorService;
    private final AiEvaluationService evaluationService;
    private final ScamSimilarityEngine similarityEngine;

    public AiTestController(GeminiService geminiService,
                            SpringAiCopilotService copilotService,
                            SpringAiInvestigatorService investigatorService,
                            AiEvaluationService evaluationService,
                            ScamSimilarityEngine similarityEngine) {
        this.geminiService = geminiService;
        this.copilotService = copilotService;
        this.investigatorService = investigatorService;
        this.evaluationService = evaluationService;
        this.similarityEngine = similarityEngine;
    }

    @GetMapping("/api/ai/test")
    public AiAnalysisResult testAI() {
        return geminiService.analyzeJob(
                "Pay ₹500 registration fee before interview. Contact only on WhatsApp."
        );
    }

    @PostMapping("/api/ai/copilot")
    public ResponseEntity<CopilotResponse> askCopilot(
            @Valid @RequestBody CopilotRequest request) {
        return ResponseEntity.ok(copilotService.advise(request));
    }

    @PostMapping("/api/ai/investigate")
    public ResponseEntity<InvestigateResponse> investigate(
            @Valid @RequestBody InvestigateRequest request) {
        return ResponseEntity.ok(investigatorService.investigate(request));
    }

    @GetMapping("/api/ai/investigate/sessions")
    public ResponseEntity<List<String>> listInvestigationSessions() {
        return ResponseEntity.ok(investigatorService.listUserSessions());
    }

    @DeleteMapping("/api/ai/investigate/{sessionId}")
    public ResponseEntity<Void> clearInvestigation(@PathVariable String sessionId) {
        investigatorService.clearSession(sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/ai/evaluate")
    public ResponseEntity<EvaluateResponse> evaluateResponse(
            @Valid @RequestBody EvaluateRequest request) {
        return ResponseEntity.ok(evaluationService.evaluate(request));
    }

    @GetMapping("/api/ai/rag/search")
    public ResponseEntity<List<Map<String, Object>>> semanticSearch(
            @RequestParam("query") String query,
            @RequestParam(value = "topK", defaultValue = "3") int topK) {
        List<Map<String, Object>> results = similarityEngine.findSemanticMatches(query, topK, 0.30)
                .stream()
                .map(doc -> Map.<String, Object>of(
                        "id", doc.getId(),
                        "similarityPercent", Math.round(similarityEngine.calculateSemanticScorePercent(doc) * 10.0) / 10.0,
                        "metadata", doc.getMetadata(),
                        "content", doc.getText()
                ))
                .toList();
        return ResponseEntity.ok(results);
    }
}
