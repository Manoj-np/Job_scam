package com.jobshield.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.evaluation.FactCheckingEvaluator;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingModel;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingOptions;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import com.jobshield.ai.mcp.JobShieldMcpTools;
import com.jobshield.ai.rag.LocalScamInvestigatorChatModel;
import com.jobshield.ai.rag.LocalSemanticEmbeddingModel;

/**
 * Spring AI Core Configuration:
 * 1. Semantic RAG & VectorStore (SimpleVectorStore with Google GenAI / LocalSemanticEmbeddingModel fallback).
 * 2. Grounded QuestionAnswerAdvisor for scam investigator reasoning.
 * 3. Persistent JDBC Chat Memory (scoped per-user/thread).
 * 4. Model Context Protocol (MCP) tool provider for external assistants.
 * 5. Relevancy & Fact-Checking LLM evaluators.
 */
@Configuration
public class SpringAiConfig {

    private static final Logger log = LoggerFactory.getLogger(SpringAiConfig.class);

    @Bean
    public GoogleGenAiEmbeddingConnectionDetails googleGenAiEmbeddingConnectionDetails(
            @Value("${gemini.api.key:${GCP_API_KEY:}}") String apiKey) {

        String effectiveKey = (apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("${")) ? apiKey : "demo-api-key";
        return GoogleGenAiEmbeddingConnectionDetails.builder()
                .apiKey(effectiveKey)
                .projectId("jobshield-project")
                .build();
    }

    @Bean
    @Primary
    public EmbeddingModel embeddingModel(
            @Value("${gemini.api.key:${GCP_API_KEY:}}") String apiKey,
            LocalSemanticEmbeddingModel localSemanticModel) {

        if (apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("${") && !apiKey.equalsIgnoreCase("test_api_key")) {
            try {
                GoogleGenAiEmbeddingConnectionDetails connectionDetails = GoogleGenAiEmbeddingConnectionDetails.builder()
                        .apiKey(apiKey)
                        .build();

                GoogleGenAiTextEmbeddingOptions options = GoogleGenAiTextEmbeddingOptions.builder()
                        .build();

                log.info("Initialized Google GenAI EmbeddingModel with remote connection.");
                return new GoogleGenAiTextEmbeddingModel(connectionDetails, options);
            } catch (Throwable t) {
                log.warn("Failed to initialize GoogleGenAiTextEmbeddingModel, using LocalSemanticEmbeddingModel fallback: {}", t.getMessage());
            }
        }

        log.info("Using resilient LocalSemanticEmbeddingModel for deterministic offline vector embeddings.");
        return localSemanticModel;
    }

    @Bean
    @Primary
    public VectorStore vectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    @Bean
    public QuestionAnswerAdvisor questionAnswerAdvisor(VectorStore vectorStore) {
        return QuestionAnswerAdvisor.builder(vectorStore).build();
    }

    @Bean
    public ChatMemory chatMemory(ObjectProvider<ChatMemoryRepository> repositoryProvider) {
        ChatMemoryRepository repository = repositoryProvider.getIfAvailable(InMemoryChatMemoryRepository::new);
        log.info("Wiring ChatMemory with ChatMemoryRepository implementation: {}", repository.getClass().getSimpleName());

        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(40)
                .build();
    }

    @Bean
    public ChatClient.Builder chatClientBuilder(
            ObjectProvider<ChatModel> chatModelProvider,
            LocalScamInvestigatorChatModel localChatModel) {

        ChatModel model = chatModelProvider.getIfAvailable(() -> localChatModel);
        return ChatClient.builder(model);
    }

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    public MethodToolCallbackProvider jobShieldMethodToolCallbackProvider(JobShieldMcpTools mcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(mcpTools)
                .build();
    }

    @Bean
    public RelevancyEvaluator relevancyEvaluator(ChatClient.Builder chatClientBuilder) {
        return RelevancyEvaluator.builder()
                .chatClientBuilder(chatClientBuilder)
                .build();
    }

    @Bean
    public FactCheckingEvaluator factCheckingEvaluator(ChatClient.Builder chatClientBuilder) {
        return FactCheckingEvaluator.builder(chatClientBuilder)
                .build();
    }
}
