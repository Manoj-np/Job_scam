package com.jobshield.jobs;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import com.jobshield.ai.GeminiService;
import com.jobshield.ai.dto.AiAnalysisResult;
import com.jobshield.auth.repository.UserRepository;
import com.jobshield.campaign.entity.ScamCampaign;
import com.jobshield.campaign.repository.ScamCampaignRepository;
import com.jobshield.jobs.dto.AnalyzeJobRequest;
import com.jobshield.jobs.dto.AnalyzeJobResponse;
import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.repository.JobAnalysisRepository;
import com.jobshield.jobs.service.impl.JobAnalysisServiceImpl;
import com.jobshield.jobs.util.ScamPatternGenerator.ScamPatternGenerator;
import com.jobshield.jobs.util.ScamSimilarityEngine.ScamSimilarityEngine;
import com.jobshield.pdf.PdfService;

@ExtendWith(MockitoExtension.class)
class JobAnalysisServiceTest {

    @Mock
    private JobAnalysisRepository jobAnalysisRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GeminiService geminiService;
    @Mock
    private ScamCampaignRepository scamCampaignRepository;
    @Mock
    private PdfService pdfService;

    @Spy
    private ScamPatternGenerator scamPatternGenerator = new ScamPatternGenerator();
    @Spy
    private ScamSimilarityEngine similarityEngine = new ScamSimilarityEngine();

    @InjectMocks
    private JobAnalysisServiceImpl jobAnalysisService;

    @BeforeEach
    void clearContextBefore() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void clearContextAfter() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Anonymous POST /api/jobs/analyze should succeed without throwing User not found")
    void testAnalyzeJob_AnonymousUser_Succeeds() {
        AnalyzeJobRequest request = new AnalyzeJobRequest();
        request.setCompanyName("Google LLC");
        request.setJobTitle("Backend Engineer");
        request.setSalary("$160k");
        request.setJobDescription("Build Spring Boot microservices in Java 17.");

        when(geminiService.analyzeJob(any())).thenReturn(new AiAnalysisResult(12, "LOW", "Legitimate corporate role."));
        when(jobAnalysisRepository.save(any(JobAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        AnalyzeJobResponse response = jobAnalysisService.analyzeJob(request);

        assertEquals(12, response.getRiskScore());
        assertEquals("LOW", response.getRiskLevel());
        assertEquals(0, response.getMatchedScams());
        verify(scamCampaignRepository, never()).save(any(ScamCampaign.class));
        verify(jobAnalysisRepository, times(1)).save(any(JobAnalysis.class));
    }

    @Test
    @DisplayName("High similarity scam should reuse existing ScamCampaign")
    void testAnalyzeJob_ReusesMatchingCampaign() {
        ScamCampaign existingCampaign = new ScamCampaign();
        existingCampaign.setCampaignCode("CMP-EXISTING");

        JobAnalysis previous = new JobAnalysis();
        previous.setCompanyName("Apex Staffing");
        previous.setScamPattern("FEE|TELEGRAM|URGENT");
        previous.setCampaign(existingCampaign);

        AnalyzeJobRequest request = new AnalyzeJobRequest();
        request.setCompanyName("Apex Talent");
        request.setJobTitle("Data Entry");
        request.setJobDescription("Urgent! Contact Telegram and pay registration fee.");

        when(geminiService.analyzeJob(any())).thenReturn(new AiAnalysisResult(90, "HIGH", "Advance fee scam."));
        when(jobAnalysisRepository.findAll()).thenReturn(List.of(previous));
        when(jobAnalysisRepository.save(any(JobAnalysis.class))).thenAnswer(inv -> inv.getArgument(0));

        AnalyzeJobResponse response = jobAnalysisService.analyzeJob(request);

        assertEquals(1, response.getMatchedScams());
        assertEquals(100.0, response.getHighestSimilarity(), 0.01);
        assertEquals(List.of("Apex Staffing"), response.getSimilarCompanies());
        verify(scamCampaignRepository, never()).save(any(ScamCampaign.class));
    }
}
