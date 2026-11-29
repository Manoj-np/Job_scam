package com.jobshield.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.H2ChatMemoryRepositoryDialect;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.jobshield.ai.dto.InvestigateRequest;
import com.jobshield.ai.dto.InvestigateResponse;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;

class SpringAiJdbcChatMemoryTest {

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void testJdbcChatMemoryPersistsAcrossServiceRestartsAndScopesToUser() {
        SingleConnectionDataSource dataSource = new SingleConnectionDataSource(
                "jdbc:h2:mem:chatmem_test;DB_CLOSE_DELAY=-1", "sa", "", true);
        new ResourceDatabasePopulator(
                new ClassPathResource("org/springframework/ai/chat/memory/repository/jdbc/schema-h2.sql"))
                .execute(dataSource);

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        JdbcChatMemoryRepository repo = JdbcChatMemoryRepository.builder()
                .jdbcTemplate(jdbcTemplate)
                .dialect(new H2ChatMemoryRepositoryDialect())
                .build();

        JobAnalysisRepository emptyRepo = (JobAnalysisRepository) Proxy.newProxyInstance(
                JobAnalysisRepository.class.getClassLoader(),
                new Class<?>[]{JobAnalysisRepository.class},
                (proxy, method, args) -> List.of()
        );
        JobScamTools tools = new JobScamTools(new ScamPatternGenerator(), emptyRepo);

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("demo@jobshield.com", "n/a", List.of()));

        ChatMemory memoryBeforeRestart = MessageWindowChatMemory.builder()
                .chatMemoryRepository(repo)
                .maxMessages(20)
                .build();
        SpringAiInvestigatorServiceImpl service1 = new SpringAiInvestigatorServiceImpl(
                null, memoryBeforeRestart, repo, new PiiRedactionAdvisor(), tools, null, "");

        InvestigateResponse turn1 = service1.investigate(
                new InvestigateRequest("thread-1", "Recruiter on Telegram asked for SSN 123-45-6789."));
        assertEquals(1, turn1.getTurnCount());
        assertTrue(turn1.isPiiRedacted());

        // Simulate server restart with a fresh MessageWindowChatMemory + service instance over the same JDBC repo
        JdbcChatMemoryRepository repoAfterRestart = JdbcChatMemoryRepository.builder()
                .jdbcTemplate(jdbcTemplate)
                .dialect(new H2ChatMemoryRepositoryDialect())
                .build();
        ChatMemory memoryAfterRestart = MessageWindowChatMemory.builder()
                .chatMemoryRepository(repoAfterRestart)
                .maxMessages(20)
                .build();
        SpringAiInvestigatorServiceImpl service2 = new SpringAiInvestigatorServiceImpl(
                null, memoryAfterRestart, repoAfterRestart, new PiiRedactionAdvisor(), tools, null, "");

        List<String> userSessions = service2.listUserSessions();
        assertTrue(userSessions.contains("thread-1"));

        InvestigateResponse turn2 = service2.investigate(
                new InvestigateRequest("thread-1", "Now they want me to deposit a check."));
        assertEquals(2, turn2.getTurnCount());
        assertTrue(turn2.getReply().contains("HIGH-RISK"));

        // Verify raw SSN was never persisted in SQL table
        List<String> persistedContents = jdbcTemplate.queryForList(
                "SELECT content FROM SPRING_AI_CHAT_MEMORY", String.class);
        assertFalse(persistedContents.isEmpty());
        assertTrue(persistedContents.stream().noneMatch(c -> c.contains("123-45-6789")));
    }
}
