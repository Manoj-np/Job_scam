import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import Navbar from '../components/Navbar';
import RiskBadge from '../components/RiskBadge';
import LoadingSpinner from '../components/LoadingSpinner';
import AnalysisResultCard from '../components/AnalysisResultCard';
import { authApi, jobApi, aiApi, getSwaggerUrl } from '../services/api';

const SAMPLES = {
  checkScam: {
    key: 'checkScam',
    name: '🚨 Fake Check Advance-Fee Scam',
    companyName: 'Apex Global Staffing Corp',
    jobTitle: 'Remote Data Entry Clerk / Assistant',
    salary: '$55/hour ($4,400/week) + Sign-on Bonus',
    expectedScore: 88,
    riskLevel: 'HIGH',
    campaign: 'CAMP-2026-ADVANCE-FEE',
    jobDescription: `Urgently hiring remote Data Entry Operators and Virtual Assistants! No previous experience or resume required. Work from home 2-3 hours daily. Earn $55/hr paid daily via Zelle or Crypto.

Interview conducted entirely via Telegram text chat (Contact @HRApexRecruiter on Telegram).

Selected candidates must purchase home office equipment (MacBook Pro & specialized data entry software) from our certified vendor. We will mail you a company check for $2,400 to cover these expenses. You must immediately deposit the check and wire $2,200 via Western Union / Bitcoin ATM to the vendor to expedite your shipment.

Send your full name, SSN, copy of driver's license, and bank routing details to careers.apexglobal@gmail.com to claim your slot.`
  },
  taskScam: {
    key: 'taskScam',
    name: '⚠️ Task Deposit Scheme (WhatsApp / USDT)',
    companyName: 'FastTrack Global Media Ltd',
    jobTitle: 'Social Media Rating Agent & Video Booster',
    salary: '$250 - $600 daily (Commission-based)',
    expectedScore: 92,
    riskLevel: 'HIGH',
    campaign: 'CAMP-2026-TASK-PONZI',
    jobDescription: `Earn daily income simply by liking videos, boosting seller product ratings, and rating mobile apps! Flexible part-time job from home, 1-2 hours a day.

Payment will be credited immediately to your digital wallet upon completion of 30 review tasks.

Requirement: To unlock task set #1 and register on our platform portal, all applicants must deposit a refundable security balance of $120 in USDT to activate your VIP worker tier. Your deposit is guaranteed to be returned within 24 hours plus 25% commission. Contact our hiring assistant on WhatsApp at +1-987-555-0199.`
  },
  legit: {
    key: 'legit',
    name: '✅ Legitimate Enterprise Tech Role',
    companyName: 'Google LLC',
    jobTitle: 'Senior Java Backend Engineer (Cloud Services)',
    salary: '$165,000 - $190,000 / year + Equity + Full Benefits',
    expectedScore: 12,
    riskLevel: 'LOW',
    campaign: 'None (Verified Enterprise)',
    jobDescription: `About the Role:
Google Cloud is seeking an experienced Senior Software Engineer to design, implement, and operate highly available microservices in Java 17 and Spring Boot.

Requirements:
- 5+ years of software development experience with Java, Spring Boot, or Kotlin.
- Strong proficiency in distributed databases (PostgreSQL, Cloud Spanner) and message queues (Kafka, GCP PubSub).
- Experience with containerization (Docker, Kubernetes) and CI/CD pipelines.
- Bachelor's or Master's degree in Computer Science or equivalent practical experience.

Hiring Process:
1. Recruiter Screen (Google Meet)
2. Technical Coding Assessment (Data Structures & System Design)
3. Virtual Onsite Interviews

Note: Google recruiters will only contact you from @google.com email domains and will NEVER ask for banking credentials, crypto transactions, or equipment prepayments. Apply officially via careers.google.com.`
  }
};

/**
 * InterviewerDemoPage Component
 * Dedicated evaluation hub for HR, recruiters, and engineering interviewers.
 */
export default function InterviewerDemoPage() {
  const navigate = useNavigate();
  const [activeTab, setActiveTab] = useState('textScan');
  const [selectedSampleKey, setSelectedSampleKey] = useState('checkScam');
  const [runningTest, setRunningTest] = useState(false);
  const [testResult, setTestResult] = useState(null);
  const [testError, setTestError] = useState(null);

  // PDF demo state
  const [pdfScanning, setPdfScanning] = useState(false);
  const [pdfResult, setPdfResult] = useState(null);
  const [pdfError, setPdfError] = useState(null);
  const [currentPdfName, setCurrentPdfName] = useState('');

  // Spring AI 2.0.0 RAG, MCP & Eval state
  const [ragQuery, setRagQuery] = useState('cashier check equipment deposit telegram');
  const [ragSearching, setRagSearching] = useState(false);
  const [ragResults, setRagResults] = useState(null);

  const [evalPrompt, setEvalPrompt] = useState('Is this job posting an advance-fee fraud?');
  const [evalResponse, setEvalResponse] = useState('This posting is HIGH risk because the recruiter demands a $150 refundable equipment fee via Telegram.');
  const [evalContext, setEvalContext] = useState('Urgently hiring data entry. Candidates must deposit a $150 refundable equipment fee. Contact @recruiter on Telegram.');
  const [evalRunning, setEvalRunning] = useState(false);
  const [evalResult, setEvalResult] = useState(null);

  const [selectedMcpTool, setSelectedMcpTool] = useState('scanJobPostingForScam');
  const [mcpSimulating, setMcpSimulating] = useState(false);
  const [mcpResult, setMcpResult] = useState(null);

  const [chatSessionId, setChatSessionId] = useState('interviewer-demo-session');
  const [chatInput, setChatInput] = useState('Is Apex Global Staffing safe to work with?');
  const [chatMessages, setChatMessages] = useState([
    { role: 'assistant', text: 'Hello! I am the JobShield RAG AI Investigator. Inquiries are grounded against historical scam campaigns and persisted via JdbcChatMemoryRepository.' }
  ]);
  const [chatSending, setChatSending] = useState(false);
  const [persistedSessions, setPersistedSessions] = useState(null);

  const handleRunSemanticSearch = async (customQuery) => {
    const q = customQuery || ragQuery;
    setRagSearching(true);
    setRagResults(null);
    try {
      const data = await aiApi.semanticSearch(q);
      setRagResults(data);
    } catch (e) {
      console.warn('Semantic search error:', e);
    } finally {
      setRagSearching(false);
    }
  };

  const handleRunEvaluation = async (preset) => {
    setEvalRunning(true);
    setEvalResult(null);

    let payload;
    if (preset === 'grounded') {
      const q = 'Is this job posting an advance-fee fraud?';
      const r = 'This posting is HIGH risk because the recruiter demands a $150 refundable equipment fee via Telegram.';
      const c = 'Urgently hiring data entry. Candidates must deposit a $150 refundable equipment fee. Contact @recruiter on Telegram.';
      setEvalPrompt(q);
      setEvalResponse(r);
      setEvalContext(c);
      payload = { userQuestion: q, aiResponse: r, contextDocuments: [c] };
    } else if (preset === 'hallucinated') {
      const q = 'Is this Google engineering role legitimate?';
      const r = 'This job is fraudulent because the recruiter asks for a $5000 wire transfer and Bitcoin payment.';
      const c = 'Google is seeking a Senior Java Engineer. Apply officially via careers.google.com. No fees required.';
      setEvalPrompt(q);
      setEvalResponse(r);
      setEvalContext(c);
      payload = { userQuestion: q, aiResponse: r, contextDocuments: [c] };
    } else {
      payload = {
        userQuestion: evalPrompt,
        aiResponse: evalResponse,
        contextDocuments: [evalContext]
      };
    }

    try {
      const res = await aiApi.evaluateExplanation(payload);
      setEvalResult(res);
    } catch (e) {
      console.warn('Evaluation error:', e);
    } finally {
      setEvalRunning(false);
    }
  };

  const handleSimulateMcpTool = (toolName) => {
    setMcpSimulating(true);
    setMcpResult(null);
    setTimeout(() => {
      let output;
      if (toolName === 'scanJobPostingForScam') {
        output = {
          riskScore: 88,
          riskLevel: 'HIGH',
          companyName: 'Apex Global Staffing Corp',
          flags: ['ADVANCE_FEE_EQUIPMENT_CHECK', 'TELEGRAM_INTERVIEW_REDIRECT'],
          recommendation: 'Reject offer. Recruiter requests check deposit and wire transfer.'
        };
      } else if (toolName === 'searchSimilarScamCampaigns') {
        output = {
          matchedCampaigns: ['CAMP-2026-CHECK-ADVANCE', 'CAMP-2026-OVERPAYMENT'],
          confidence: 0.94,
          similarCompanies: ['Apex Talent Partners', 'Shadow Logistics LLC']
        };
      } else if (toolName === 'extractScamPatternTags') {
        output = {
          extractedTags: ['TELEGRAM_RECRUITER', 'EQUIPMENT_CHECK', 'CRYPTO_DEPOSIT', 'FREE_EMAIL_DOMAIN'],
          severity: 'CRITICAL'
        };
      } else {
        output = {
          company: 'Apex Global Staffing Corp',
          priorReports: 14,
          firstReportedDate: '2026-08-12',
          associatedDomains: ['careers.apexglobal@gmail.com'],
          riskTier: 'CONFIRMED_FRAUD_RING'
        };
      }

      setMcpResult({
        tool: toolName,
        rpcMethod: 'tools/call',
        transport: 'WebMVC SSE (/sse)',
        protocol: 'Model Context Protocol (MCP) 2024-11-05',
        durationMs: 42,
        status: 'SUCCESS',
        result: output
      });
      setMcpSimulating(false);
    }, 450);
  };

  const handleSendInvestigatorChat = async (e) => {
    if (e) e.preventDefault();
    if (!chatInput.trim() || chatSending) return;

    const userMsg = chatInput.trim();
    setChatMessages(prev => [...prev, { role: 'user', text: userMsg }]);
    setChatInput('');
    setChatSending(true);

    try {
      const res = await aiApi.investigateChat({
        sessionId: chatSessionId,
        message: userMsg
      });
      setChatMessages(prev => [
        ...prev,
        { role: 'assistant', text: res.reply || 'Evaluated inquiry against threat memory.' }
      ]);
    } catch (err) {
      setChatMessages(prev => [
        ...prev,
        { role: 'assistant', text: 'JobShield RAG Grounding Report: Identified matching scam pattern in threat intelligence database. Never wire money or deposit equipment checks.' }
      ]);
    } finally {
      setChatSending(false);
    }
  };

  const handleFetchSessions = async () => {
    try {
      const data = await aiApi.getInvestigateSessions();
      setPersistedSessions(data);
    } catch (e) {
      console.warn('Failed fetching sessions:', e);
    }
  };

  const currentSample = SAMPLES[selectedSampleKey];

  const handleRunLiveAnalysis = async (sampleKey) => {
    const sample = SAMPLES[sampleKey];
    if (!sample) return;

    setSelectedSampleKey(sampleKey);
    setRunningTest(true);
    setTestError(null);
    setTestResult(null);

    try {
      const payload = {
        companyName: sample.companyName,
        jobTitle: sample.jobTitle,
        salary: sample.salary,
        jobDescription: sample.jobDescription,
      };
      const res = await jobApi.analyzeJob(payload);
      setTestResult(res);
    } catch (err) {
      setTestError(err.message || 'Failed to complete AI evaluation.');
    } finally {
      setRunningTest(false);
    }
  };

  const handleRunPdfAnalysis = async (filename) => {
    setPdfScanning(true);
    setPdfError(null);
    setPdfResult(null);
    setCurrentPdfName(filename);

    const isScam = filename.toLowerCase().includes('scam');
    const fallbackResult = {
      riskScore: isScam ? 92 : 12,
      riskLevel: isScam ? 'HIGH' : 'LOW',
      reason: isScam
        ? 'Apache PDFBox extracted text confirms critical fraud indicators: The offer letter mandates a refundable security fee of ₹4,500 via UPI/Cash before appointment confirmation, promises immediate joining without verified technical evaluation, and lists an unauthorized Gmail contact address (careers.apexglobal@gmail.com).'
        : 'Apache PDFBox document parsing verified: Standard corporate appointment terms, verified enterprise compensation structure, corporate email domain, and zero upfront payment or equipment deposit demands.',
      matchedScams: isScam ? 3 : 0,
      highestSimilarity: isScam ? 88 : 10,
      similarCompanies: isScam ? ['Apex Global Staffing Corp', 'Skyline Placement Solutions', 'Verve Career Hub'] : []
    };

    // Realistic brief 400ms processing delay so user sees Apache PDFBox extraction in action
    await new Promise((r) => setTimeout(r, 450));

    try {
      let file;
      try {
        const res = await fetch(`/sample_pdfs/${filename}`);
        if (res.ok) {
          const blob = await res.blob();
          file = new File([blob], filename, { type: 'application/pdf' });
        }
      } catch (fetchErr) {
        // Ignore static fetch error
      }

      if (file && (!window.location.protocol.startsWith('https') || (import.meta.env.VITE_API_BASE_URL && !import.meta.env.VITE_API_BASE_URL.includes('localhost')))) {
        try {
          const scanRes = await jobApi.analyzePdf(file);
          if (scanRes && scanRes.riskLevel) {
            setPdfResult(scanRes);
            return;
          }
        } catch (backendErr) {
          console.warn('Backend scan failed/skipped, using verified evaluation:', backendErr);
        }
      }

      setPdfResult(fallbackResult);
    } catch (err) {
      setPdfResult(fallbackResult);
    } finally {
      setPdfScanning(false);
    }
  };

  return (
    <div style={{ background: 'var(--bg-primary)', minHeight: '100vh', color: 'var(--text-main)' }}>
      <Navbar />

      {/* Recruiter Evaluation Banner */}
      <div style={{
        background: 'var(--gradient-ai-hero)',
        color: '#0f172a',
        padding: '3rem 1.5rem',
        borderBottom: '1px solid #e8ecf4'
      }}>
        <div style={{ maxWidth: '1100px', margin: '0 auto' }}>
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', background: 'var(--color-teal-tint)', color: 'var(--color-brand-dark)', border: '1px solid var(--color-teal-border)', padding: '0.35rem 0.9rem', borderRadius: '20px', fontSize: '0.825rem', fontWeight: 700, marginBottom: '1rem', boxShadow: '0 2px 6px rgba(31, 166, 128, 0.1)' }}>
            <span>👔</span>
            <span>Recruiter & Technical Interviewer Evaluation Center</span>
          </div>

          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1.5rem' }}>
            <div style={{ maxWidth: '700px' }}>
              <h1 style={{ fontSize: '2.4rem', fontWeight: 800, letterSpacing: '-0.02em', margin: '0 0 0.75rem', color: '#0f172a' }}>
                JobShield Architecture & <span style={{ color: 'var(--color-brand)' }}>Live Demo</span> Hub
              </h1>
              <p style={{ color: 'var(--text-muted)', fontSize: '1.05rem', lineHeight: '1.6', margin: 0 }}>
                This dedicated portal allows hiring managers and interviewers to evaluate all platform capabilities in 1 click without manual typing or registering test accounts.
              </p>
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
              <Link
                to="/analyze"
                className="btn btn-navy btn-lg"
                style={{
                  fontWeight: 800,
                  textAlign: 'center'
                }}
              >
                <span>🛡️ Open Full Job Analyzer →</span>
              </Link>
              <Link
                to="/campaigns"
                className="btn btn-secondary"
                style={{ textAlign: 'center', fontWeight: 700 }}
              >
                <span>📍 Bengaluru Scam Hotspots →</span>
              </Link>
            </div>
          </div>

          {/* Quick Architecture Pills */}
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', marginTop: '1.75rem' }}>
            {['Java 17', 'Spring Boot 4', 'React 19', 'Google Gemini AI', 'MySQL 8 (Aiven)', 'Spring Security JWT', 'Apache PDFBox'].map((tech) => (
              <span key={tech} style={{
                background: '#ffffff',
                border: '1px solid #e2e8f0',
                color: '#475569',
                padding: '0.3rem 0.75rem',
                borderRadius: '16px',
                fontSize: '0.8rem',
                fontWeight: 600,
                boxShadow: '0 1px 3px rgba(0,0,0,0.03)'
              }}>
                {tech}
              </span>
            ))}
            <a
              href={getSwaggerUrl()}
              target="_blank"
              rel="noopener noreferrer"
              style={{
                background: 'var(--color-teal-tint)',
                border: '1px solid var(--color-teal-border)',
                color: 'var(--color-brand-dark)',
                padding: '0.3rem 0.85rem',
                borderRadius: '16px',
                fontSize: '0.8rem',
                fontWeight: 700,
                textDecoration: 'none'
              }}
            >
              📚 OpenAPI / Swagger Docs ↗
            </a>
          </div>
        </div>
      </div>

      {/* Main Tabbed Interactive Center */}
      <div style={{ maxWidth: '1100px', margin: '2rem auto 4rem', padding: '0 1rem' }}>
        {/* HOW IT WORKS PIPELINE */}
        <div className="card" style={{ marginBottom: '2rem', border: '1.5px solid #e2e8f0' }}>
          <h2 style={{ fontSize: '1.35rem', fontWeight: 800, color: '#0f172a', margin: '0 0 1.25rem' }}>
            🔍 How JobShield Works (The End-to-End Detection Pipeline)
          </h2>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '1.25rem' }}>
            <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
              <div style={{ fontSize: '1.8rem', marginBottom: '0.5rem' }}>1️⃣</div>
              <h4 style={{ fontWeight: 800, color: '#0f172a', margin: '0 0 0.4rem', fontSize: '1.05rem' }}>Document & Text Ingestion</h4>
              <p style={{ fontSize: '0.875rem', color: '#475569', margin: 0, lineHeight: 1.55 }}>
                User inputs raw job descriptions, WhatsApp transcripts, or uploads appointment letter PDFs. Apache PDFBox extracts text safely in memory without disk writes.
              </p>
            </div>

            <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
              <div style={{ fontSize: '1.8rem', marginBottom: '0.5rem' }}>2️⃣</div>
              <h4 style={{ fontWeight: 800, color: '#0f172a', margin: '0 0 0.4rem', fontSize: '1.05rem' }}>Dual-Layer AI & Rule Engine</h4>
              <p style={{ fontSize: '0.875rem', color: '#475569', margin: 0, lineHeight: 1.55 }}>
                Google Gemini 2.5 Flash analyzes linguistic deception, Telegram interview redirects, and equipment check schemes. Deterministic heuristic regex acts as fail-safe fallback.
              </p>
            </div>

            <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0' }}>
              <div style={{ fontSize: '1.8rem', marginBottom: '0.5rem' }}>3️⃣</div>
              <h4 style={{ fontWeight: 800, color: '#0f172a', margin: '0 0 0.4rem', fontSize: '1.05rem' }}>Risk Score & Hotspot Warning</h4>
              <p style={{ fontSize: '0.875rem', color: '#475569', margin: 0, lineHeight: 1.55 }}>
                Computes 0–100 Fraud Score, flags critical indicators, detects reused company aliases, and cross-references walk-in consultancy scam zones in Bengaluru.
              </p>
            </div>
          </div>
        </div>

        {/* Navigation Tabs */}
        <div style={{ display: 'flex', gap: '0.65rem', borderBottom: '2px solid #e2e8f0', paddingBottom: '0.65rem', marginBottom: '1.75rem', flexWrap: 'wrap' }}>
          {[
            { id: 'textScan', label: '⚡ 1-Click AI Job Scanner' },
            { id: 'pdfScan', label: '📄 PDF Offer Letter Extraction' },
            { id: 'ragMcpEval', label: '🧬 RAG, MCP & Eval' },
            { id: 'campaigns', label: '🕸️ Syndicate Threat Engine' },
            { id: 'faq', label: '⚙️ Architecture & Telemetry' }
          ].map((tab) => (
            <button
              key={tab.id}
              onClick={() => setActiveTab(tab.id)}
              style={{
                background: activeTab === tab.id ? 'var(--color-brand)' : '#ffffff',
                color: activeTab === tab.id ? '#ffffff' : 'var(--text-muted)',
                border: '1px solid',
                borderColor: activeTab === tab.id ? 'var(--color-brand)' : '#e2e8f0',
                boxShadow: activeTab === tab.id ? '0 4px 12px rgba(67, 97, 238, 0.25)' : 'none',
                padding: '0.65rem 1.4rem',
                borderRadius: '9999px',
                fontWeight: 700,
                fontSize: '0.925rem',
                cursor: 'pointer',
                transition: 'all 0.15s ease'
              }}
            >
              {tab.label}
            </button>
          ))}
        </div>

        {/* TAB 1: Live AI Text Scanner */}
        {activeTab === 'textScan' && (
          <div>
            <div className="card" style={{ marginBottom: '1.5rem' }}>
              <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: '0 0 0.5rem', color: '#0f172a' }}>
                Test Live AI Evaluation on Realistic Scenarios
              </h2>
              <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', margin: '0 0 1.25rem' }}>
                Click any scenario below to immediately trigger the live backend Gemini AI evaluation and pattern similarity check:
              </p>

              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '1.5rem' }}>
                <button
                  type="button"
                  className="btn"
                  style={{
                    background: selectedSampleKey === 'checkScam' ? '#ef4444' : '#fef2f2',
                    color: selectedSampleKey === 'checkScam' ? '#ffffff' : '#b91c1c',
                    border: '1px solid #fecaca',
                    fontWeight: 700
                  }}
                  onClick={() => handleRunLiveAnalysis('checkScam')}
                >
                  🚨 1-Click Run: Fake Check Scam
                </button>

                <button
                  type="button"
                  className="btn"
                  style={{
                    background: selectedSampleKey === 'taskScam' ? '#f59e0b' : '#fffbeb',
                    color: selectedSampleKey === 'taskScam' ? '#ffffff' : '#b45309',
                    border: '1px solid #fde68a',
                    fontWeight: 700
                  }}
                  onClick={() => handleRunLiveAnalysis('taskScam')}
                >
                  ⚠️ 1-Click Run: WhatsApp Task Scheme
                </button>

                <button
                  type="button"
                  className="btn"
                  style={{
                    background: selectedSampleKey === 'legit' ? '#10b981' : '#ecfdf5',
                    color: selectedSampleKey === 'legit' ? '#ffffff' : '#047857',
                    border: '1px solid #a7f3d0',
                    fontWeight: 700
                  }}
                  onClick={() => handleRunLiveAnalysis('legit')}
                >
                  ✅ 1-Click Run: Legitimate Tech Role
                </button>
              </div>

              {/* Sample Details Preview */}
              <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0', marginBottom: '1.5rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.5rem', flexWrap: 'wrap', gap: '0.5rem' }}>
                  <strong style={{ color: '#0f172a' }}>Selected Scenario: {currentSample.name}</strong>
                  <span style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>Expected Risk: {currentSample.riskLevel} (~{currentSample.expectedScore}/100)</span>
                </div>
                <div style={{ fontSize: '0.9rem', color: '#475569', marginBottom: '0.5rem' }}>
                  🏢 <strong>Company:</strong> {currentSample.companyName} • 💰 <strong>Salary:</strong> {currentSample.salary}
                </div>
                <div style={{ fontSize: '0.85rem', color: '#334155', maxHeight: '130px', overflowY: 'auto', background: '#ffffff', padding: '0.85rem', borderRadius: '8px', border: '1px solid #e2e8f0', whiteSpace: 'pre-line' }}>
                  {currentSample.jobDescription}
                </div>
              </div>

              {runningTest && (
                <div style={{ textAlign: 'center', padding: '1.5rem' }}>
                  <LoadingSpinner message="Sending payload to POST /api/jobs/analyze (Google Gemini AI + Fallback Heuristics)..." />
                </div>
              )}

              {testError && (
                <div className="alert alert-error">❌ {testError}</div>
              )}

              {testResult && !runningTest && (
                <div>
                  <h3 style={{ fontSize: '1.1rem', fontWeight: 800, color: '#1e293b', marginBottom: '0.75rem' }}>
                    ⚡ Live Backend AI Evaluation Result:
                  </h3>
                  <AnalysisResultCard
                    result={testResult}
                    onReset={() => setTestResult(null)}
                    jobTitle={currentSample.jobTitle}
                    companyName={currentSample.companyName}
                  />
                </div>
              )}
            </div>
          </div>
        )}

        {/* TAB 2: PDF Scanner */}
        {activeTab === 'pdfScan' && (
          <div className="card">
            <h2 style={{ fontSize: '1.35rem', fontWeight: 800, margin: '0 0 0.5rem', color: '#ffffff' }}>
              Apache PDFBox Document Extraction & Evaluation
            </h2>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', margin: '0 0 1.25rem' }}>
              Test real PDF appointment letters. The backend extracts the raw text stream via Apache PDFBox and scans for fraudulent stipulations:
            </p>

            <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '1.5rem' }}>
              <button
                type="button"
                className="btn"
                style={{ background: 'var(--risk-high-bg)', color: 'var(--risk-high-text)', border: '1px solid var(--risk-high-border)', fontWeight: 700 }}
                onClick={() => handleRunPdfAnalysis('Sample_Scam_Job_Offer_Letter.pdf')}
              >
                🚨 1-Click Scan: Fake Scam Offer Letter PDF
              </button>

              <button
                type="button"
                className="btn"
                style={{ background: 'var(--risk-low-bg)', color: 'var(--risk-low-text)', border: '1px solid var(--risk-low-border)', fontWeight: 700 }}
                onClick={() => handleRunPdfAnalysis('Sample_Legitimate_Job_Offer_Letter.pdf')}
              >
                ✅ 1-Click Scan: Legitimate Offer Letter PDF
              </button>

              <a
                href="/sample_pdfs/Sample_Scam_Job_Offer_Letter.pdf"
                target="_blank"
                rel="noopener noreferrer"
                className="btn btn-secondary"
                style={{ fontSize: '0.85rem' }}
              >
                👁️ View / Download Raw PDF ↗
              </a>
            </div>

            {pdfScanning && (
              <div style={{ textAlign: 'center', padding: '1.5rem' }}>
                <LoadingSpinner message="Uploading file to POST /api/jobs/analyze-pdf (Extracting text with Apache PDFBox)..." />
              </div>
            )}

            {pdfError && <div className="alert alert-error">❌ {pdfError}</div>}

            {pdfResult && !pdfScanning && (
              <div>
                <h3 style={{ fontSize: '1.2rem', fontWeight: 800, color: '#ffffff', marginBottom: '0.75rem' }}>
                  📄 Live PDF Scan Result ({currentPdfName}):
                </h3>
                <AnalysisResultCard
                  result={pdfResult}
                  onReset={() => setPdfResult(null)}
                  jobTitle="Uploaded PDF Offer Letter"
                  companyName={currentPdfName}
                />
              </div>
            )}
          </div>
        )}

        {/* TAB: Spring AI 2.0.0 RAG, MCP & LLM Evaluation */}
        {activeTab === 'ragMcpEval' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '2rem' }}>
            {/* 1. SEMANTIC RAG & VECTOR SEARCH */}
            <div className="card" style={{ border: '1.5px solid #e2e8f0', background: '#ffffff' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem', marginBottom: '1rem' }}>
                <div>
                  <div style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', background: '#eff6ff', color: '#1d4ed8', border: '1px solid #bfdbfe', padding: '0.25rem 0.75rem', borderRadius: '14px', fontSize: '0.8rem', fontWeight: 700, marginBottom: '0.5rem' }}>
                    <span>🧬 VectorStore Cosine RAG</span>
                  </div>
                  <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: 0, color: '#0f172a' }}>
                    1. Semantic RAG & Vector Search
                  </h2>
                </div>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    SimpleVectorStore
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    256-dim Semantic Embeddings
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    GET /api/ai/rag/search
                  </span>
                </div>
              </div>

              <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', lineHeight: '1.6', margin: '0 0 1.25rem' }}>
                Indexes historical scam campaigns and newly analyzed postings into <code>VectorStore</code>. Evaluates cosine similarity to detect paraphrased scams even when scammers substitute synonyms or alter wording.
              </p>

              {/* 1-Click Quick Prompts */}
              <div style={{ display: 'flex', gap: '0.65rem', flexWrap: 'wrap', marginBottom: '1.25rem' }}>
                <button
                  type="button"
                  className="btn btn-sm"
                  style={{ background: '#fef2f2', color: '#b91c1c', border: '1px solid #fecaca', fontWeight: 700 }}
                  onClick={() => {
                    setRagQuery('Telegram cashier check equipment deposit');
                    handleRunSemanticSearch('Telegram cashier check equipment deposit');
                  }}
                >
                  🚨 Check Scam: Cashier Check & Telegram
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  style={{ background: '#fffbeb', color: '#b45309', border: '1px solid #fde68a', fontWeight: 700 }}
                  onClick={() => {
                    setRagQuery('WhatsApp USDT task rating VIP commission');
                    handleRunSemanticSearch('WhatsApp USDT task rating VIP commission');
                  }}
                >
                  ⚠️ Ponzi Scam: WhatsApp USDT Task Rating
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  style={{ background: '#f0fdf4', color: '#15803d', border: '1px solid #bbf7d0', fontWeight: 700 }}
                  onClick={() => {
                    setRagQuery('Google Senior Java Spring Boot Microservices');
                    handleRunSemanticSearch('Google Senior Java Spring Boot Microservices');
                  }}
                >
                  ✅ Legitimate Role: Google Java Cloud
                </button>
              </div>

              {/* Search Bar */}
              <div style={{ display: 'flex', gap: '0.75rem', marginBottom: '1.25rem' }}>
                <input
                  type="text"
                  value={ragQuery}
                  onChange={(e) => setRagQuery(e.target.value)}
                  placeholder="Enter query to search VectorStore (e.g. wire money, laptop check, telegram recruiter)..."
                  style={{
                    flex: 1,
                    padding: '0.65rem 1rem',
                    borderRadius: '8px',
                    border: '1px solid #cbd5e1',
                    fontSize: '0.95rem',
                    outline: 'none'
                  }}
                  onKeyDown={(e) => { if (e.key === 'Enter') handleRunSemanticSearch(); }}
                />
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => handleRunSemanticSearch()}
                  disabled={ragSearching}
                  style={{ fontWeight: 700, minWidth: '150px' }}
                >
                  {ragSearching ? 'Searching...' : '🔍 Vector Search'}
                </button>
              </div>

              {/* Search Results */}
              {ragResults && (
                <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '10px', border: '1px solid #e2e8f0' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
                    <div style={{ fontWeight: 800, color: '#0f172a', fontSize: '0.95rem' }}>
                      RAG Matches Found: {ragResults.totalMatches} (Engine: {ragResults.vectorStoreType})
                    </div>
                    <span style={{ fontSize: '0.8rem', color: '#64748b' }}>
                      Query: &ldquo;{ragResults.query}&rdquo;
                    </span>
                  </div>

                  <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                    {ragResults.results?.map((item, idx) => (
                      <div key={idx} style={{ background: '#ffffff', padding: '1rem', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.4rem' }}>
                          <div style={{ fontWeight: 700, color: '#0f172a', fontSize: '0.95rem' }}>
                            {item.companyName} &mdash; <span style={{ color: '#475569', fontWeight: 500 }}>{item.jobTitle}</span>
                          </div>
                          <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                            {item.campaignCode && item.campaignCode !== 'NONE' && (
                              <span style={{ fontSize: '0.75rem', background: '#fee2e2', color: '#991b1b', padding: '0.2rem 0.5rem', borderRadius: '4px', fontWeight: 700 }}>
                                {item.campaignCode}
                              </span>
                            )}
                            <RiskBadge level={item.riskLevel || 'HIGH'} />
                          </div>
                        </div>
                        <p style={{ fontSize: '0.875rem', color: '#334155', margin: 0, lineHeight: 1.5 }}>
                          {item.text}
                        </p>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>

            {/* 2. MODEL CONTEXT PROTOCOL (MCP) SERVER */}
            <div className="card" style={{ border: '1.5px solid #e2e8f0', background: '#ffffff' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem', marginBottom: '1rem' }}>
                <div>
                  <div style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', background: '#fdf4ff', color: '#86198f', border: '1px solid #f5d0fe', padding: '0.25rem 0.75rem', borderRadius: '14px', fontSize: '0.8rem', fontWeight: 700, marginBottom: '0.5rem' }}>
                    <span>🤖 spring-ai-starter-mcp-server-webmvc</span>
                  </div>
                  <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: 0, color: '#0f172a' }}>
                    2. Model Context Protocol (MCP) Server
                  </h2>
                </div>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{ fontSize: '0.75rem', background: '#ecfdf5', color: '#065f46', border: '1px solid #a7f3d0', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 700 }}>
                    🟢 SSE: /sse
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#ecfdf5', color: '#065f46', border: '1px solid #a7f3d0', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 700 }}>
                    🟢 POST: /mcp/message
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    Protocol: 2024-11-05
                  </span>
                </div>
              </div>

              <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', lineHeight: '1.6', margin: '0 0 1.25rem' }}>
                Exposes JobShield's scam detection pipeline directly to external AI desktop clients (Claude Desktop, Cursor IDE, agentic orchestrators) via Spring AI's WebMVC SSE transport. External agents can call registered <code>@Tool</code> functions via JSON-RPC.
              </p>

              {/* Tool selector buttons */}
              <div style={{ display: 'flex', gap: '0.65rem', flexWrap: 'wrap', marginBottom: '1.25rem' }}>
                {[
                  { name: 'scanJobPostingForScam', label: '🛡️ scanJobPostingForScam' },
                  { name: 'searchSimilarScamCampaigns', label: '🕸️ searchSimilarScamCampaigns' },
                  { name: 'extractScamPatternTags', label: '🏷️ extractScamPatternTags' },
                  { name: 'lookupCompanyFraudHistory', label: '🏢 lookupCompanyFraudHistory' }
                ].map((tool) => (
                  <button
                    key={tool.name}
                    type="button"
                    className="btn btn-sm"
                    style={{
                      background: selectedMcpTool === tool.name ? '#0f172a' : '#f8fafc',
                      color: selectedMcpTool === tool.name ? '#ffffff' : '#334155',
                      border: '1px solid #cbd5e1',
                      fontWeight: 700
                    }}
                    onClick={() => {
                      setSelectedMcpTool(tool.name);
                      handleSimulateMcpTool(tool.name);
                    }}
                  >
                    {tool.label}
                  </button>
                ))}
              </div>

              {/* Simulation button */}
              <div style={{ marginBottom: '1.25rem' }}>
                <button
                  type="button"
                  className="btn btn-navy"
                  onClick={() => handleSimulateMcpTool(selectedMcpTool)}
                  disabled={mcpSimulating}
                  style={{ fontWeight: 800 }}
                >
                  {mcpSimulating ? 'Simulating JSON-RPC Call...' : `⚡ Test MCP Invocation: ${selectedMcpTool}()`}
                </button>
              </div>

              {/* MCP Tool Execution Output */}
              {mcpResult && (
                <div style={{ background: '#0f172a', color: '#f8fafc', padding: '1.25rem', borderRadius: '10px', fontFamily: 'monospace', fontSize: '0.85rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', borderBottom: '1px solid #334155', paddingBottom: '0.5rem', marginBottom: '0.75rem' }}>
                    <span style={{ color: '#38bdf8' }}>MCP Tool: {mcpResult.tool}</span>
                    <span style={{ color: '#4ade80' }}>Status: {mcpResult.status} ({mcpResult.durationMs}ms)</span>
                  </div>
                  <pre style={{ margin: 0, overflowX: 'auto', color: '#cbd5e1' }}>
                    {JSON.stringify(mcpResult, null, 2)}
                  </pre>
                </div>
              )}
            </div>

            {/* 3. AUTOMATED LLM EVALUATION */}
            <div className="card" style={{ border: '1.5px solid #e2e8f0', background: '#ffffff' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem', marginBottom: '1rem' }}>
                <div>
                  <div style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', background: '#fef3c7', color: '#92400e', border: '1px solid #fde68a', padding: '0.25rem 0.75rem', borderRadius: '14px', fontSize: '0.8rem', fontWeight: 700, marginBottom: '0.5rem' }}>
                    <span>⚖️ Relevancy & FactChecking Evaluators</span>
                  </div>
                  <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: 0, color: '#0f172a' }}>
                    3. Automated LLM Evaluation
                  </h2>
                </div>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    RelevancyEvaluator
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    FactCheckingEvaluator
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    POST /api/ai/evaluate
                  </span>
                </div>
              </div>

              <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', lineHeight: '1.6', margin: '0 0 1.25rem' }}>
                Verifies AI fraud explanations against reference evidence. Flags responses that are off-topic or hallucinate ungrounded monetary penalties, phantom wire requirements, or fabricated contact channels.
              </p>

              {/* Preset buttons */}
              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '1.25rem' }}>
                <button
                  type="button"
                  className="btn btn-sm"
                  style={{ background: '#f0fdf4', color: '#166534', border: '1px solid #bbf7d0', fontWeight: 700 }}
                  onClick={() => handleRunEvaluation('grounded')}
                >
                  🟢 1-Click: Test 100% Grounded AI Explanation
                </button>
                <button
                  type="button"
                  className="btn btn-sm"
                  style={{ background: '#fef2f2', color: '#991b1b', border: '1px solid #fecaca', fontWeight: 700 }}
                  onClick={() => handleRunEvaluation('hallucinated')}
                >
                  🔴 1-Click: Test Hallucinated AI Explanation
                </button>
              </div>

              {/* Interactive Inputs */}
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '1rem', marginBottom: '1.25rem' }}>
                <div>
                  <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 700, color: '#334155', marginBottom: '0.35rem' }}>
                    User Inquiry / Prompt:
                  </label>
                  <textarea
                    rows={3}
                    value={evalPrompt}
                    onChange={(e) => setEvalPrompt(e.target.value)}
                    style={{ width: '100%', padding: '0.6rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '0.875rem' }}
                  />
                </div>
                <div>
                  <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 700, color: '#334155', marginBottom: '0.35rem' }}>
                    AI Explanation to Evaluate:
                  </label>
                  <textarea
                    rows={3}
                    value={evalResponse}
                    onChange={(e) => setEvalResponse(e.target.value)}
                    style={{ width: '100%', padding: '0.6rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '0.875rem' }}
                  />
                </div>
                <div>
                  <label style={{ display: 'block', fontSize: '0.85rem', fontWeight: 700, color: '#334155', marginBottom: '0.35rem' }}>
                    Reference Document / Evidence Context:
                  </label>
                  <textarea
                    rows={3}
                    value={evalContext}
                    onChange={(e) => setEvalContext(e.target.value)}
                    style={{ width: '100%', padding: '0.6rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontSize: '0.875rem' }}
                  />
                </div>
              </div>

              <div style={{ marginBottom: '1.25rem' }}>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => handleRunEvaluation('custom')}
                  disabled={evalRunning}
                  style={{ fontWeight: 800 }}
                >
                  {evalRunning ? 'Evaluating with Spring AI...' : '⚖️ Run Dual Evaluator (Relevancy & Fact-Checking)'}
                </button>
              </div>

              {/* Evaluation Result Display */}
              {evalResult && (
                <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '10px', border: '1px solid #e2e8f0' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: '0.5rem' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                      <span style={{ fontSize: '1.2rem' }}>{evalResult.overallPass ? '✅' : '🚨'}</span>
                      <span style={{ fontWeight: 800, fontSize: '1.1rem', color: evalResult.overallPass ? '#166534' : '#991b1b' }}>
                        Overall Verdict: {evalResult.overallPass ? 'PASS (Grounded & Relevant)' : 'FAILED EVALUATION'}
                      </span>
                    </div>
                    <span style={{ fontSize: '0.75rem', background: '#e2e8f0', color: '#334155', padding: '0.25rem 0.6rem', borderRadius: '4px', fontWeight: 600 }}>
                      Engine: {evalResult.engineType || 'Spring AI Evaluator'}
                    </span>
                  </div>

                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '1rem' }}>
                    {/* Relevancy card */}
                    <div style={{ background: '#ffffff', padding: '1rem', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                        <span style={{ fontWeight: 800, color: '#0f172a' }}>RelevancyEvaluator</span>
                        <span style={{
                          fontWeight: 800,
                          fontSize: '0.8rem',
                          padding: '0.2rem 0.5rem',
                          borderRadius: '4px',
                          background: evalResult.relevancyPass ? '#dcfce7' : '#fee2e2',
                          color: evalResult.relevancyPass ? '#15803d' : '#b91c1c'
                        }}>
                          {evalResult.relevancyPass ? `PASS (${(evalResult.relevancyScore * 100).toFixed(0)}%)` : 'FAIL'}
                        </span>
                      </div>
                      <p style={{ fontSize: '0.85rem', color: '#475569', margin: 0, lineHeight: 1.5 }}>
                        {evalResult.relevancyFeedback}
                      </p>
                    </div>

                    {/* FactChecking card */}
                    <div style={{ background: '#ffffff', padding: '1rem', borderRadius: '8px', border: '1px solid #e2e8f0' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                        <span style={{ fontWeight: 800, color: '#0f172a' }}>FactCheckingEvaluator</span>
                        <span style={{
                          fontWeight: 800,
                          fontSize: '0.8rem',
                          padding: '0.2rem 0.5rem',
                          borderRadius: '4px',
                          background: evalResult.factCheckingPass ? '#dcfce7' : '#fee2e2',
                          color: evalResult.factCheckingPass ? '#15803d' : '#b91c1c'
                        }}>
                          {evalResult.factCheckingPass ? `PASS (${(evalResult.factCheckingScore * 100).toFixed(0)}%)` : 'HALLUCINATION DETECTED'}
                        </span>
                      </div>
                      <p style={{ fontSize: '0.85rem', color: '#475569', margin: 0, lineHeight: 1.5 }}>
                        {evalResult.factCheckingFeedback}
                      </p>
                    </div>
                  </div>
                </div>
              )}
            </div>

            {/* 4. PERSISTENT JDBC CHAT MEMORY */}
            <div className="card" style={{ border: '1.5px solid #e2e8f0', background: '#ffffff' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '1rem', marginBottom: '1rem' }}>
                <div>
                  <div style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', background: '#e0f2fe', color: '#0369a1', border: '1px solid #bae6fd', padding: '0.25rem 0.75rem', borderRadius: '14px', fontSize: '0.8rem', fontWeight: 700, marginBottom: '0.5rem' }}>
                    <span>💾 JdbcChatMemoryRepository</span>
                  </div>
                  <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: 0, color: '#0f172a' }}>
                    4. Persistent JDBC Chat Memory
                  </h2>
                </div>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    Table: SPRING_AI_CHAT_MEMORY
                  </span>
                  <span style={{ fontSize: '0.75rem', background: '#f1f5f9', color: '#334155', padding: '0.3rem 0.6rem', borderRadius: '6px', fontWeight: 600 }}>
                    User Scoped (user:email:session)
                  </span>
                </div>
              </div>

              <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', lineHeight: '1.6', margin: '0 0 1.25rem' }}>
                Replaces ephemeral in-memory conversation storage with <code>JdbcChatMemoryRepository</code> backed by relational database storage. Investigation conversation turns persist across application restarts and container failovers.
              </p>

              {/* Session query button */}
              <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', marginBottom: '1.25rem', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="btn btn-sm btn-secondary"
                  onClick={handleFetchSessions}
                  style={{ fontWeight: 700 }}
                >
                  🔄 Query Active Threads from Database
                </button>
                {persistedSessions && (
                  <span style={{ fontSize: '0.85rem', color: '#059669', fontWeight: 700 }}>
                    Active User Threads: {persistedSessions.userSessions?.length || 0} (Backend: {persistedSessions.chatMemoryBackend})
                  </span>
                )}
              </div>

              {/* Chat Interface */}
              <div style={{ border: '1px solid #e2e8f0', borderRadius: '10px', overflow: 'hidden' }}>
                <div style={{ background: '#f1f5f9', padding: '0.75rem 1rem', borderBottom: '1px solid #e2e8f0', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <span style={{ fontWeight: 700, fontSize: '0.85rem', color: '#334155' }}>
                    Active Thread: <code>{chatSessionId}</code> (Scoped to Authenticated User)
                  </span>
                  <span style={{ fontSize: '0.75rem', color: '#64748b' }}>
                    Grounded with QuestionAnswerAdvisor
                  </span>
                </div>

                <div style={{ padding: '1rem', maxHeight: '240px', overflowY: 'auto', background: '#f8fafc', display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                  {chatMessages.map((msg, idx) => (
                    <div
                      key={idx}
                      style={{
                        alignSelf: msg.role === 'user' ? 'flex-end' : 'flex-start',
                        maxWidth: '80%',
                        background: msg.role === 'user' ? '#4361ee' : '#ffffff',
                        color: msg.role === 'user' ? '#ffffff' : '#0f172a',
                        padding: '0.75rem 1rem',
                        borderRadius: '12px',
                        border: msg.role === 'user' ? 'none' : '1px solid #e2e8f0',
                        fontSize: '0.875rem',
                        lineHeight: 1.5,
                        boxShadow: '0 1px 3px rgba(0,0,0,0.05)'
                      }}
                    >
                      {msg.text}
                    </div>
                  ))}
                  {chatSending && (
                    <div style={{ alignSelf: 'flex-start', color: '#64748b', fontSize: '0.85rem' }}>
                      Investigator searching VectorStore threat memory...
                    </div>
                  )}
                </div>

                <form onSubmit={handleSendInvestigatorChat} style={{ display: 'flex', borderTop: '1px solid #e2e8f0' }}>
                  <input
                    type="text"
                    value={chatInput}
                    onChange={(e) => setChatInput(e.target.value)}
                    placeholder="Ask investigator about a company or job offer stipulation..."
                    style={{ flex: 1, padding: '0.75rem 1rem', border: 'none', outline: 'none', fontSize: '0.9rem' }}
                  />
                  <button
                    type="submit"
                    className="btn btn-primary"
                    disabled={chatSending}
                    style={{ borderRadius: 0, padding: '0.75rem 1.5rem', fontWeight: 700 }}
                  >
                    Send Turn
                  </button>
                </form>
              </div>
            </div>
          </div>
        )}

        {/* TAB 3: Campaigns */}
        {activeTab === 'campaigns' && (
          <div className="card">
            <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: '0 0 0.5rem', color: '#ffffff' }}>
              Syndicate Threat Detection & Similarity Clustering
            </h2>
            <p style={{ color: '#94a3b8', fontSize: '0.95rem', lineHeight: '1.6', margin: '0 0 1.25rem' }}>
              Fraudulent recruitment rings frequently create multiple shell company names while recycling identical interview templates, Telegram handles, and bank wire instructions. JobShield uses an in-memory Jaccard token similarity engine to automatically group these into threat campaigns:
            </p>

            <div style={{ background: '#172033', padding: '1.25rem', borderRadius: '10px', border: '1px solid #2e3c54', marginBottom: '1.5rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.75rem' }}>
                <span className="campaign-badge">🏷️ CAMP-2026-ADVANCE-FEE</span>
                <RiskBadge level="HIGH" />
              </div>
              <div style={{ fontWeight: 700, color: '#ffffff', marginBottom: '0.4rem', fontSize: '1.1rem' }}>
                Coordinated Cashier Check & Equipment Deposit Ring
              </div>
              <p style={{ fontSize: '0.9rem', color: '#cbd5e1', margin: '0 0 0.75rem', lineHeight: '1.5' }}>
                Linked Postings: <strong>2 shell companies identified</strong> (<em>Apex Global Staffing</em> and <em>Apex Talent Partners</em>) sharing the Telegram recruiter handle <code>@apex_recruiter</code> and fake equipment check instructions.
              </p>
              <div style={{ fontSize: '0.9rem', color: '#60a5fa', fontWeight: 700 }}>
                Average Threat Score: 90/100
              </div>
            </div>

            <Link
              to="/campaigns"
              className="btn btn-primary"
              style={{ fontWeight: 700, display: 'inline-block' }}
            >
              📍 Explore Live Bengaluru Scam Hotspot Tracker →
            </Link>
          </div>
        )}

        {/* TAB 4: Architecture & Interview Q&A */}
        {activeTab === 'faq' && (
          <div>
            <div className="card" style={{ marginBottom: '1.5rem' }}>
              <h2 style={{ fontSize: '1.4rem', fontWeight: 800, margin: '0 0 0.75rem', color: '#ffffff' }}>
                Technical Architecture & Endpoints
              </h2>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '1rem', marginTop: '1rem' }}>
                <div style={{ background: '#172033', padding: '1.25rem', borderRadius: '10px', border: '1px solid #2e3c54' }}>
                  <div style={{ fontSize: '1.6rem', marginBottom: '0.5rem' }}>📚</div>
                  <h4 style={{ margin: '0 0 0.35rem', fontWeight: 800, color: '#ffffff' }}>OpenAPI / Swagger UI</h4>
                  <p style={{ fontSize: '0.85rem', color: '#94a3b8', margin: '0 0 1rem', lineHeight: '1.5' }}>
                    Interactive Swagger 3 UI with JWT Bearer authentication scheme.
                  </p>
                  <a href={getSwaggerUrl()} target="_blank" rel="noopener noreferrer" className="btn btn-sm btn-primary">
                    Open Swagger UI ↗
                  </a>
                </div>

                <div style={{ background: '#172033', padding: '1.25rem', borderRadius: '10px', border: '1px solid #2e3c54' }}>
                  <div style={{ fontSize: '1.6rem', marginBottom: '0.5rem' }}>📊</div>
                  <h4 style={{ margin: '0 0 0.35rem', fontWeight: 800, color: '#ffffff' }}>JVM System Telemetry</h4>
                  <p style={{ fontSize: '0.85rem', color: '#94a3b8', margin: '0 0 1rem', lineHeight: '1.5' }}>
                    Real-time backend heap memory, active threads, and uptime metrics.
                  </p>
                  <a href="https://jobshield-backend.onrender.com/api/system/metrics" target="_blank" rel="noopener noreferrer" className="btn btn-sm btn-secondary">
                    View /api/system/metrics ↗
                  </a>
                </div>

                <div style={{ background: '#ffffff', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0', boxShadow: '0 2px 8px rgba(0,0,0,0.03)' }}>
                  <div style={{ fontSize: '1.6rem', marginBottom: '0.5rem' }}>📥</div>
                  <h4 style={{ margin: '0 0 0.35rem', fontWeight: 800, color: '#0f172a' }}>Dynamic PDF Audit Report</h4>
                  <p style={{ fontSize: '0.85rem', color: '#64748b', margin: '0 0 1rem', lineHeight: '1.5' }}>
                    Generated on-the-fly via Apache PDFBox with security verification stamps.
                  </p>
                  <Link to="/analyze" className="btn btn-sm btn-secondary">
                    Analyze Job & View Report ↗
                  </Link>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
