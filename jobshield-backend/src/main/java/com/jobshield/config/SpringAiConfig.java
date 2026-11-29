package com.jobshield.config;

import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jobshield.ai.JobScamTools;
import com.jobshield.ai.JobShieldMcpTools;
import com.jobshield.ai.LocalSemanticEmbeddingModel;

@Configuration
public class SpringAiConfig {

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    @Bean
    @ConditionalOnMissingBean(ChatMemory.class)
    public ChatMemory chatMemory(ObjectProvider<ChatMemoryRepository> repositoryProvider,
                                 ObjectProvider<JdbcTemplate> jdbcTemplateProvider) {
        ChatMemoryRepository repository = repositoryProvider.getIfAvailable();
        JdbcTemplate jdbcTemplate = jdbcTemplateProvider.getIfAvailable();

        if (repository != null && jdbcTemplate != null) {
            try {
                // Include PRIMARY KEY (conversation_id, sequence_id) for Aiven MySQL (sql_require_primary_key=ON)
                jdbcTemplate.execute("""
                        CREATE TABLE IF NOT EXISTS SPRING_AI_CHAT_MEMORY (
                            conversation_id VARCHAR(36) NOT NULL,
                            content TEXT NOT NULL,
                            type VARCHAR(10) NOT NULL,
                            timestamp TIMESTAMP NOT NULL,
                            sequence_id BIGINT NOT NULL,
                            PRIMARY KEY (conversation_id, sequence_id)
                        )
                        """);
            } catch (Exception ex) {
                System.err.println("JDBC ChatMemory table init failed, falling back to InMemoryChatMemoryRepository: " + ex.getMessage());
                repository = new InMemoryChatMemoryRepository();
            }
        } else if (repository == null) {
            repository = new InMemoryChatMemoryRepository();
        }

        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(20)
                .build();
    }

    @Bean
    @ConditionalOnMissingBean(VectorStore.class)
    public VectorStore vectorStore(ObjectProvider<EmbeddingModel> embeddingModelProvider) {
        EmbeddingModel remoteModel = embeddingModelProvider.getIfAvailable();
        EmbeddingModel effectiveModel = wrapWithFallback(remoteModel);
        return SimpleVectorStore.builder(effectiveModel).build();
    }

    @Bean
    public QuestionAnswerAdvisor questionAnswerAdvisor(VectorStore vectorStore) {
        return QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder()
                        .topK(3)
                        .similarityThreshold(0.45)
                        .build())
                .build();
    }

    @Bean
    public ToolCallbackProvider jobShieldMcpToolProvider(JobScamTools jobScamTools,
                                                         JobShieldMcpTools mcpTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(jobScamTools, mcpTools)
                .build();
    }

    private EmbeddingModel wrapWithFallback(EmbeddingModel remoteModel) {
        LocalSemanticEmbeddingModel localFallback = new LocalSemanticEmbeddingModel();
        boolean hasLiveKey = geminiApiKey != null
                && !geminiApiKey.isBlank()
                && !"not-configured".equalsIgnoreCase(geminiApiKey)
                && !"test_api_key".equalsIgnoreCase(geminiApiKey);

        if (!hasLiveKey || remoteModel == null) {
            return localFallback;
        }

        return new EmbeddingModel() {
            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                try {
                    return remoteModel.call(request);
                } catch (Exception ex) {
                    return localFallback.call(request);
                }
            }

            @Override
            public float[] embed(Document document) {
                try {
                    return remoteModel.embed(document);
                } catch (Exception ex) {
                    return localFallback.embed(document);
                }
            }

            @Override
            public float[] embed(String text) {
                try {
                    return remoteModel.embed(text);
                } catch (Exception ex) {
                    return localFallback.embed(text);
                }
            }

            @Override
            public int dimensions() {
                try {
                    return remoteModel.dimensions();
                } catch (Exception ex) {
                    return localFallback.dimensions();
                }
            }
        };
    }
}
