package com.jobshield.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jobshield.ai.dto.AiAnalysisResult;
import com.jobshield.ai.evaluation.AiEvaluationService;
import com.jobshield.ai.evaluation.EvaluateRequest;
import com.jobshield.ai.evaluation.EvaluateResponse;
import com.jobshield.ai.investigator.SpringAiInvestigatorService;

@RestController
@RequestMapping("/api/ai")
public class AiTestController {

    private final GeminiService geminiService;
    private final VectorStore vectorStore;
    private final SpringAiInvestigatorService investigatorService;
    private final AiEvaluationService evaluationService;

    public AiTestController(
            GeminiService geminiService,
            VectorStore vectorStore,
            SpringAiInvestigatorService investigatorService,
            AiEvaluationService evaluationService) {

        this.geminiService = geminiService;
        this.vectorStore = vectorStore;
        this.investigatorService = investigatorService;
        this.evaluationService = evaluationService;
    }

    @GetMapping("/test")
    public AiAnalysisResult testAI() {
        return geminiService.analyzeJob(
                "Pay ₹500 registration fee before interview. Contact only on WhatsApp."
        );
    }

    /**
     * 1. Semantic RAG & Vector Search
     * Performs cosine-similarity lookup over indexed scam campaigns and job descriptions.
     */
    @GetMapping("/rag/search")
    public ResponseEntity<Map<String, Object>> searchRag(
            @RequestParam("query") String query,
            @RequestParam(value = "topK", defaultValue = "4") int topK) {

        List<Document> documents = vectorStore.similaritySearch(
                SearchRequest.builder().query(query).topK(topK).build()
        );

        List<Map<String, Object>> matches = new ArrayList<>();
        for (Document doc : documents) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("text", doc.getText());
            item.put("companyName", doc.getMetadata().getOrDefault("companyName", "Unknown"));
            item.put("jobTitle", doc.getMetadata().getOrDefault("jobTitle", "Position"));
            item.put("riskScore", doc.getMetadata().getOrDefault("riskScore", 0));
            item.put("riskLevel", doc.getMetadata().getOrDefault("riskLevel", "UNKNOWN"));
            item.put("campaignCode", doc.getMetadata().getOrDefault("campaignCode", "NONE"));
            matches.add(item);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("query", query);
        response.put("totalMatches", matches.size());
        response.put("vectorStoreType", vectorStore.getClass().getSimpleName());
        response.put("results", matches);

        return ResponseEntity.ok(response);
    }

    /**
     * 2. Persistent JDBC Chat Memory
     * Lists active investigation conversation threads.
     */
    @GetMapping("/investigate/sessions")
    public ResponseEntity<Map<String, Object>> getInvestigateSessions() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName()))
                ? auth.getName()
                : "demo@jobshield.com";

        List<String> userSessions = investigatorService.getSessionsForUser(email);
        List<String> allSessions = investigatorService.getAllSessions();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("userEmail", email);
        response.put("userSessions", userSessions);
        response.put("allActiveThreads", allSessions);
        response.put("chatMemoryBackend", "JdbcChatMemoryRepository (Persistent MySQL/H2)");

        return ResponseEntity.ok(response);
    }

    /**
     * Interactive chat with the RAG-grounded scam investigator agent.
     */
    @PostMapping("/investigate/chat")
    public ResponseEntity<Map<String, Object>> chatInvestigator(@RequestBody Map<String, String> body) {
        String sessionId = body.getOrDefault("sessionId", "default-session");
        String message = body.getOrDefault("message", "Is this job offer legitimate?");

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName()))
                ? auth.getName()
                : "demo@jobshield.com";

        String reply = investigatorService.investigate(sessionId, message, email);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("sessionId", sessionId);
        response.put("reply", reply);
        response.put("userEmail", email);
        response.put("timestamp", System.currentTimeMillis());

        return ResponseEntity.ok(response);
    }

    /**
     * 4. Automated LLM Evaluation (RelevancyEvaluator + FactCheckingEvaluator)
     * Verifies AI explanations stay on-topic and do not hallucinate ungrounded fraud markers.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<EvaluateResponse> evaluateAiExplanation(@RequestBody EvaluateRequest request) {
        EvaluateResponse response = evaluationService.evaluate(request);
        return ResponseEntity.ok(response);
    }
}
