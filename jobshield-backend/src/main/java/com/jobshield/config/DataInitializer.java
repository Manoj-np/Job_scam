package com.jobshield.config;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.jobshield.auth.entity.User;
import com.jobshield.auth.repository.UserRepository;
import com.jobshield.campaign.entity.ScamCampaign;
import com.jobshield.campaign.repository.ScamCampaignRepository;
import com.jobshield.jobs.entity.JobAnalysis;
import com.jobshield.jobs.repository.JobAnalysisRepository;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final JobAnalysisRepository jobAnalysisRepository;
    private final ScamCampaignRepository scamCampaignRepository;
    private final PasswordEncoder passwordEncoder;
    private final VectorStore vectorStore;

    public DataInitializer(UserRepository userRepository,
                           JobAnalysisRepository jobAnalysisRepository,
                           ScamCampaignRepository scamCampaignRepository,
                           PasswordEncoder passwordEncoder,
                           ObjectProvider<VectorStore> vectorStoreProvider) {
        this.userRepository = userRepository;
        this.jobAnalysisRepository = jobAnalysisRepository;
        this.scamCampaignRepository = scamCampaignRepository;
        this.passwordEncoder = passwordEncoder;
        this.vectorStore = vectorStoreProvider.getIfAvailable();
    }

    @Override
    public void run(String... args) {
        // Ensure default Interviewer / Recruiter demo account exists
        User demoUser = userRepository.findByEmail("demo@jobshield.com")
                .orElseGet(() -> {
                    User user = new User();
                    user.setEmail("demo@jobshield.com");
                    user.setPasswordHash(passwordEncoder.encode("Password@123"));
                    user.setFirstName("Demo");
                    user.setLastName("Recruiter");
                    user.setRole("USER");
                    user.setAccountStatus("ACTIVE");
                    user.setEmailVerified(true);
                    user.setCreatedAt(LocalDateTime.now().minusDays(7));
                    user.setUpdatedAt(LocalDateTime.now());
                    return userRepository.save(user);
                });

        // Seed realistic sample scan records if the demo user has none
        if (jobAnalysisRepository.countByUser(demoUser) == 0) {
            ScamCampaign campaign = scamCampaignRepository.findByCampaignCode("CAMP-2026-ADVANCE-FEE")
                    .orElseGet(() -> {
                        ScamCampaign c = new ScamCampaign();
                        c.setCampaignCode("CAMP-2026-ADVANCE-FEE");
                        c.setCreatedAt(LocalDateTime.now().minusDays(5));
                        return scamCampaignRepository.save(c);
                    });

            JobAnalysis scamScan = new JobAnalysis();
            scamScan.setUser(demoUser);
            scamScan.setCampaign(campaign);
            scamScan.setCompanyName("Apex Global Staffing");
            scamScan.setJobTitle("Remote Data Entry Clerk");
            scamScan.setSalary("$45.00/hr (Immediate Start)");
            scamScan.setRiskScore(88);
            scamScan.setRiskLevel("HIGH");
            scamScan.setAiReason("Applicant required to deposit $150 refundable equipment insurance fee. Directed to Telegram handle @apex_recruiter. High-risk advance-fee scam markers identified.");
            scamScan.setJobDescription("Work from home data entry. Earn $45/hr without interview. Contact recruiter on Telegram @apex_recruiter. A refundable deposit of $150 is required for company laptop setup.");
            scamScan.setCreatedAt(LocalDateTime.now().minusDays(1));
            jobAnalysisRepository.save(scamScan);

            JobAnalysis linkedScamScan = new JobAnalysis();
            linkedScamScan.setUser(demoUser);
            linkedScamScan.setCampaign(campaign);
            linkedScamScan.setCompanyName("Apex Talent Partners");
            linkedScamScan.setJobTitle("Executive Virtual Assistant");
            linkedScamScan.setSalary("$48.00/hr + Weekly Bonus");
            linkedScamScan.setRiskScore(92);
            linkedScamScan.setRiskLevel("HIGH");
            linkedScamScan.setAiReason("Identical Telegram handler @apex_recruiter and cashier check equipment purchase scam discovered under alternate company registration.");
            linkedScamScan.setJobDescription("High-paying virtual assistant role. Instant interview on Telegram @apex_recruiter. Equipment deposit required via certified bank check.");
            linkedScamScan.setCreatedAt(LocalDateTime.now().minusDays(2));
            jobAnalysisRepository.save(linkedScamScan);

            JobAnalysis safeScan = new JobAnalysis();
            safeScan.setUser(demoUser);
            safeScan.setCompanyName("Google LLC");
            safeScan.setJobTitle("Senior Java Backend Engineer");
            safeScan.setSalary("$155,000 - $180,000 / year");
            safeScan.setRiskScore(12);
            safeScan.setRiskLevel("LOW");
            safeScan.setAiReason("Official corporate recruitment channel (careers.google.com). Standard multi-stage interview pipeline with comprehensive compensation and benefits package.");
            safeScan.setJobDescription("Google Cloud is hiring a Senior Java Engineer to build distributed microservices in Java 17 and Kubernetes. Comprehensive 401(k), equity, and health benefits included.");
            safeScan.setCreatedAt(LocalDateTime.now().minusDays(3));
            jobAnalysisRepository.save(safeScan);
        }

        // Index all existing job analyses into VectorStore for Semantic RAG
        indexAllAnalysesIntoVectorStore();
    }

    private void indexAllAnalysesIntoVectorStore() {
        if (vectorStore == null) {
            log.info("VectorStore bean not available, skipping RAG indexing.");
            return;
        }

        try {
            List<JobAnalysis> all = jobAnalysisRepository.findAll();
            List<Document> documents = new ArrayList<>();

            for (JobAnalysis ja : all) {
                if (ja.getJobDescription() != null && !ja.getJobDescription().isBlank()) {
                    Map<String, Object> metadata = new HashMap<>();
                    metadata.put("analysisId", ja.getAnalysisId() != null ? ja.getAnalysisId() : 0L);
                    metadata.put("companyName", ja.getCompanyName() != null ? ja.getCompanyName() : "Unknown");
                    metadata.put("jobTitle", ja.getJobTitle() != null ? ja.getJobTitle() : "Position");
                    metadata.put("riskScore", ja.getRiskScore() != null ? ja.getRiskScore() : 0);
                    metadata.put("riskLevel", ja.getRiskLevel() != null ? ja.getRiskLevel() : "LOW");
                    metadata.put("campaignCode", ja.getCampaign() != null ? ja.getCampaign().getCampaignCode() : "NONE");

                    documents.add(new Document(ja.getJobDescription(), metadata));
                }
            }

            if (!documents.isEmpty()) {
                vectorStore.add(documents);
                log.info("Successfully indexed {} job analyses into VectorStore for semantic vector search & RAG.", documents.size());
            }
        } catch (Exception e) {
            log.warn("Failed indexing records into VectorStore: {}", e.getMessage());
        }
    }
}
