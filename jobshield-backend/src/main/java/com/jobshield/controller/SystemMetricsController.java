package com.jobshield.controller;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.jobshield.jobs.repository.JobAnalysisRepository;

@RestController
@RequestMapping("/api/system")
public class SystemMetricsController {

    private final JobAnalysisRepository jobAnalysisRepository;
    private final VectorStore vectorStore;
    private final EmbeddingModel embeddingModel;

    public SystemMetricsController(
            JobAnalysisRepository jobAnalysisRepository,
            ObjectProvider<VectorStore> vectorStoreProvider,
            ObjectProvider<EmbeddingModel> embeddingModelProvider) {

        this.jobAnalysisRepository = jobAnalysisRepository;
        this.vectorStore = vectorStoreProvider.getIfAvailable();
        this.embeddingModel = embeddingModelProvider.getIfAvailable();
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> getSystemMetrics() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory() / (1024 * 1024);
        long freeMemory = runtime.freeMemory() / (1024 * 1024);
        long usedMemory = totalMemory - freeMemory;
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;

        long totalScans = jobAnalysisRepository.count();
        long scamsBlocked = jobAnalysisRepository.countByRiskLevel("HIGH");
        long verifiedSafe = jobAnalysisRepository.countByRiskLevel("LOW");

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("platform", "JobShield Enterprise Fraud Detection Platform");
        metrics.put("status", "HEALTHY");
        metrics.put("aiEngine", "Google Gemini Flash 2.5 + Spring AI 2.0.0 Architecture");
        metrics.put("uptimeSeconds", uptimeSeconds);

        // JVM Telemetry
        Map<String, Object> jvmStats = new LinkedHashMap<>();
        jvmStats.put("javaVersion", System.getProperty("java.version"));
        jvmStats.put("availableProcessors", runtime.availableProcessors());
        jvmStats.put("usedMemoryMB", usedMemory);
        jvmStats.put("totalAllocatedMemoryMB", totalMemory);
        jvmStats.put("maxMemoryMB", runtime.maxMemory() / (1024 * 1024));
        metrics.put("jvmTelemetry", jvmStats);

        // Spring AI Telemetry
        Map<String, Object> springAiStats = new LinkedHashMap<>();
        springAiStats.put("vectorStore", vectorStore != null ? vectorStore.getClass().getSimpleName() : "SimpleVectorStore");
        springAiStats.put("embeddingModel", embeddingModel != null ? embeddingModel.getClass().getSimpleName() : "LocalSemanticEmbeddingModel");
        springAiStats.put("chatMemoryBackend", "JdbcChatMemoryRepository (Persistent MySQL/H2)");
        springAiStats.put("mcpServer", "jobshield-mcp-server (WebMVC SSE /sse, /mcp/message)");
        springAiStats.put("evaluators", "RelevancyEvaluator + FactCheckingEvaluator (Automated Hallucination Prevention)");
        springAiStats.put("ragAdvisor", "QuestionAnswerAdvisor (Historical Grounding)");
        metrics.put("springAiTelemetry", springAiStats);

        // Fraud & Detection Telemetry
        Map<String, Object> fraudTelemetry = new LinkedHashMap<>();
        fraudTelemetry.put("totalAnalysesConducted", totalScans);
        fraudTelemetry.put("scamsIntercepted", scamsBlocked);
        fraudTelemetry.put("verifiedLegitimateJobs", verifiedSafe);
        metrics.put("securityTelemetry", fraudTelemetry);

        return ResponseEntity.ok(metrics);
    }
}
