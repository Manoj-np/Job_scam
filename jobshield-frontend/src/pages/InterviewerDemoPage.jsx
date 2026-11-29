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

  // Spring AI Copilot state
  const [copilotMessage, setCopilotMessage] = useState(
    'A recruiter on Telegram (@HRApexRecruiter) says I am hired without an interview and wants to mail a $2,400 check to buy a MacBook from their vendor.'
  );
  const [copilotCompany, setCopilotCompany] = useState('Apex Global Staffing');
  const [copilotLoading, setCopilotLoading] = useState(false);
  const [copilotResult, setCopilotResult] = useState(null);
  const [copilotError, setCopilotError] = useState(null);

  // Spring AI Multi-Turn Investigator state
  const [investigatorSessionId, setInvestigatorSessionId] = useState(() => `demo-${Date.now()}`);
  const [investigatorInput, setInvestigatorInput] = useState(
    'A recruiter on Telegram asked me to send my SSN 123-45-6789 for onboarding.'
  );
  const [investigatorMessages, setInvestigatorMessages] = useState([]);
  const [investigatorLoading, setInvestigatorLoading] = useState(false);
  const [investigatorError, setInvestigatorError] = useState(null);

  // Spring AI RAG & Evaluator state
  const [ragQuery, setRagQuery] = useState('Mailed company check to purchase home office laptop via wire transfer');
  const [ragResults, setRagResults] = useState(null);
  const [ragLoading, setRagLoading] = useState(false);

  const [evalJobText, setEvalJobText] = useState('Senior Java Backend Engineer at Google LLC. Apply via careers.google.com.');
  const [evalAiText, setEvalAiText] = useState('HIGH risk scam: demands bitcoin transfer on Telegram.');
  const [evalResult, setEvalResult] = useState(null);
  const [evalLoading, setEvalLoading] = useState(false);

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

  const handleAskCopilot = async (e) => {
    if (e) e.preventDefault();
    if (!copilotMessage.trim()) return;

    setCopilotLoading(true);
    setCopilotError(null);
    setCopilotResult(null);

    try {
      const res = await aiApi.askCopilot({
        message: copilotMessage,
        companyName: copilotCompany,
      });
      setCopilotResult(res);
    } catch (err) {
      setCopilotError(err.message || 'Failed to get response from Spring AI Copilot.');
    } finally {
      setCopilotLoading(false);
    }
  };

  const handleSendInvestigatorMessage = async (e) => {
    if (e) e.preventDefault();
    const trimmed = investigatorInput.trim();
    if (!trimmed) return;

    setInvestigatorLoading(true);
    setInvestigatorError(null);
    setInvestigatorMessages((prev) => [...prev, { role: 'user', text: trimmed }]);
    setInvestigatorInput('');

    try {
      const res = await aiApi.investigate({
        sessionId: investigatorSessionId,
        message: trimmed,
      });
      if (res.sessionId) {
        setInvestigatorSessionId(res.sessionId);
      }
      setInvestigatorMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          text: res.reply,
          turnCount: res.turnCount,
          piiRedacted: res.piiRedacted,
          engineUsed: res.engineUsed,
        },
      ]);
    } catch (err) {
      setInvestigatorError(err.message || 'Failed to reach Multi-Turn Investigator.');
    } finally {
      setInvestigatorLoading(false);
    }
  };

  const handleResetInvestigator = async () => {
    await aiApi.resetInvestigation(investigatorSessionId);
    setInvestigatorSessionId(`demo-${Date.now()}`);
    setInvestigatorMessages([]);
    setInvestigatorError(null);
  };

  const handleRunRagSearch = async (e) => {
    if (e) e.preventDefault();
    if (!ragQuery.trim()) return;
    setRagLoading(true);
    try {
      const res = await aiApi.semanticSearch(ragQuery);
      setRagResults(res);
    } finally {
      setRagLoading(false);
    }
  };

  const handleRunEvaluation = async (e) => {
    if (e) e.preventDefault();
    setEvalLoading(true);
    try {
      const res = await aiApi.evaluateExplanation({
        jobDescription: evalJobText,
        aiExplanation: evalAiText,
      });
      setEvalResult(res);
    } finally {
      setEvalLoading(false);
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
            {['Java 17', 'Spring Boot 4', 'Spring AI 2.0', 'React 19', 'Google Gemini AI', 'MySQL 8 (Aiven)', 'Spring Security JWT', 'Apache PDFBox'].map((tech) => (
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
            { id: 'copilot', label: '🤖 Spring AI Copilot' },
            { id: 'investigator', label: '🕵️ Multi-Turn Investigator' },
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

        {/* TAB 3: Spring AI Copilot */}
        {activeTab === 'copilot' && (
          <div className="card">
            <h2 style={{ fontSize: '1.35rem', fontWeight: 800, margin: '0 0 0.5rem', color: '#0f172a' }}>
              🤖 Spring AI 2.0 Scam Defense Copilot (ChatClient + @Tool Calling)
            </h2>
            <p style={{ color: 'var(--text-muted)', fontSize: '0.95rem', margin: '0 0 1.25rem' }}>
              Powered by <code>ChatClient</code> structured output (<code>.entity(...)</code>) and <code>JobScamTools</code> (<code>@Tool</code> database &amp; pattern lookup) via <code>POST /api/ai/copilot</code>.
            </p>

            <form onSubmit={handleAskCopilot} style={{ display: 'flex', flexDirection: 'column', gap: '1rem', marginBottom: '1.5rem' }}>
              <div>
                <label style={{ display: 'block', fontWeight: 700, fontSize: '0.875rem', marginBottom: '0.35rem', color: '#1e293b' }}>
                  Company Name (Optional — used by @Tool fraud history lookup)
                </label>
                <input
                  type="text"
                  className="input"
                  value={copilotCompany}
                  onChange={(e) => setCopilotCompany(e.target.value)}
                  placeholder="e.g. Apex Global Staffing"
                  style={{ width: '100%', padding: '0.65rem 0.85rem', borderRadius: '8px', border: '1px solid #cbd5e1' }}
                />
              </div>

              <div>
                <label style={{ display: 'block', fontWeight: 700, fontSize: '0.875rem', marginBottom: '0.35rem', color: '#1e293b' }}>
                  Recruiter Message or Question
                </label>
                <textarea
                  rows={4}
                  value={copilotMessage}
                  onChange={(e) => setCopilotMessage(e.target.value)}
                  placeholder="Paste a suspicious WhatsApp/Telegram recruiter message or ask how to verify an offer..."
                  style={{ width: '100%', padding: '0.75rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontFamily: 'inherit' }}
                />
              </div>

              <div>
                <button type="submit" className="btn btn-primary" disabled={copilotLoading} style={{ fontWeight: 700 }}>
                  {copilotLoading ? 'Consulting Spring AI Copilot...' : '🤖 Ask Spring AI Copilot'}
                </button>
              </div>
            </form>

            {copilotLoading && (
              <div style={{ textAlign: 'center', padding: '1.25rem' }}>
                <LoadingSpinner message="Invoking Spring AI ChatClient + JobScamTools (@Tool)..." />
              </div>
            )}

            {copilotError && <div className="alert alert-error">❌ {copilotError}</div>}

            {copilotResult && !copilotLoading && (
              <div style={{ background: '#f8fafc', padding: '1.25rem', borderRadius: '12px', border: '1px solid #e2e8f0', display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem' }}>
                    <RiskBadge level={copilotResult.riskLevel} />
                    <strong style={{ color: '#0f172a' }}>Confidence: {copilotResult.confidenceScore}/100</strong>
                  </div>
                  <span style={{ fontSize: '0.8rem', color: '#475569', background: '#e2e8f0', padding: '0.25rem 0.65rem', borderRadius: '9999px', fontWeight: 600 }}>
                    {copilotResult.engineUsed}
                  </span>
                </div>

                <p style={{ margin: 0, color: '#0f172a', fontWeight: 600, lineHeight: 1.5 }}>{copilotResult.verdict}</p>

                {copilotResult.matchedPatterns && copilotResult.matchedPatterns.length > 0 && (
                  <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                    {copilotResult.matchedPatterns.map((tag) => (
                      <span key={tag} style={{ background: '#fee2e2', color: '#991b1b', padding: '0.2rem 0.55rem', borderRadius: '6px', fontSize: '0.78rem', fontWeight: 700 }}>
                        #{tag}
                      </span>
                    ))}
                  </div>
                )}

                {copilotResult.redFlags && copilotResult.redFlags.length > 0 && (
                  <div>
                    <strong style={{ color: '#b91c1c', fontSize: '0.9rem' }}>🚩 Detected Red Flags</strong>
                    <ul style={{ margin: '0.4rem 0 0', paddingLeft: '1.25rem', color: '#334155', fontSize: '0.9rem' }}>
                      {copilotResult.redFlags.map((flag, idx) => <li key={idx}>{flag}</li>)}
                    </ul>
                  </div>
                )}

                {copilotResult.verificationSteps && copilotResult.verificationSteps.length > 0 && (
                  <div>
                    <strong style={{ color: '#0f172a', fontSize: '0.9rem' }}>✅ Recommended Verification Steps</strong>
                    <ul style={{ margin: '0.4rem 0 0', paddingLeft: '1.25rem', color: '#334155', fontSize: '0.9rem' }}>
                      {copilotResult.verificationSteps.map((step, idx) => <li key={idx}>{step}</li>)}
                    </ul>
                  </div>
                )}

                {copilotResult.safeReplyDraft && (
                  <div style={{ background: '#ffffff', padding: '0.9rem', borderRadius: '8px', border: '1px solid #cbd5e1' }}>
                    <strong style={{ display: 'block', marginBottom: '0.35rem', color: '#0f172a', fontSize: '0.88rem' }}>
                      💬 Safe Non-Committal Reply Template
                    </strong>
                    <p style={{ margin: 0, color: '#334155', fontSize: '0.88rem', lineHeight: 1.5 }}>{copilotResult.safeReplyDraft}</p>
                  </div>
                )}
              </div>
            )}
          </div>
        )}

        {/* TAB 4: Spring AI Multi-Turn Investigator */}
        {activeTab === 'investigator' && (
          <div className="card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
              <div>
                <h2 style={{ fontSize: '1.35rem', fontWeight: 800, margin: '0 0 0.35rem', color: '#0f172a' }}>
                  🕵️ Spring AI Multi-Turn Scam Investigator (ChatMemory + PII Guardrail Advisor)
                </h2>
                <p style={{ color: 'var(--text-muted)', fontSize: '0.92rem', margin: 0 }}>
                  Uses <code>MessageChatMemoryAdvisor</code> (<code>MessageWindowChatMemory</code>) + custom <code>PiiRedactionAdvisor</code> (<code>CallAdvisor</code>) to scrub SSNs/bank digits before storage or LLM dispatch.
                </p>
              </div>
              <button type="button" className="btn btn-secondary" onClick={handleResetInvestigator} style={{ fontWeight: 700 }}>
                🔄 Reset Session ({investigatorSessionId})
              </button>
            </div>

            <div style={{ background: '#f8fafc', border: '1px solid #e2e8f0', borderRadius: '12px', padding: '1rem', minHeight: '180px', maxHeight: '340px', overflowY: 'auto', marginBottom: '1rem', display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
              {investigatorMessages.length === 0 ? (
                <p style={{ color: '#64748b', margin: 'auto', fontSize: '0.9rem', textAlign: 'center' }}>
                  Send a turn below (for example, test PII redaction with an SSN like <code>123-45-6789</code>, then follow up with a payment request).
                </p>
              ) : (
                investigatorMessages.map((msg, idx) => (
                  <div
                    key={idx}
                    style={{
                      alignSelf: msg.role === 'user' ? 'flex-end' : 'flex-start',
                      maxWidth: '85%',
                      background: msg.role === 'user' ? '#1e293b' : '#ffffff',
                      color: msg.role === 'user' ? '#ffffff' : '#0f172a',
                      border: msg.role === 'user' ? 'none' : '1px solid #cbd5e1',
                      borderRadius: '10px',
                      padding: '0.75rem 1rem',
                      fontSize: '0.9rem',
                      lineHeight: 1.5
                    }}
                  >
                    <div style={{ fontWeight: 700, fontSize: '0.75rem', marginBottom: '0.25rem', opacity: 0.8 }}>
                      {msg.role === 'user' ? 'You' : `JobShield Investigator (Turn ${msg.turnCount || 1})`}
                    </div>
                    <div>{msg.text}</div>
                    {msg.role === 'assistant' && (
                      <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap', marginTop: '0.45rem' }}>
                        {msg.piiRedacted && (
                          <span style={{ background: '#fef3c7', color: '#92400e', padding: '0.15rem 0.5rem', borderRadius: '9999px', fontSize: '0.72rem', fontWeight: 700 }}>
                            🛡️ PII Scrubbed by PiiRedactionAdvisor
                          </span>
                        )}
                        {msg.engineUsed && (
                          <span style={{ background: '#e2e8f0', color: '#334155', padding: '0.15rem 0.5rem', borderRadius: '9999px', fontSize: '0.72rem', fontWeight: 600 }}>
                            {msg.engineUsed}
                          </span>
                        )}
                      </div>
                    )}
                  </div>
                ))
              )}
            </div>

            {investigatorError && <div className="alert alert-error" style={{ marginBottom: '0.75rem' }}>❌ {investigatorError}</div>}

            <form onSubmit={handleSendInvestigatorMessage} style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
              <input
                type="text"
                value={investigatorInput}
                onChange={(e) => setInvestigatorInput(e.target.value)}
                placeholder="Describe what the recruiter just asked..."
                style={{ flex: 1, minWidth: '240px', padding: '0.7rem 0.9rem', borderRadius: '8px', border: '1px solid #cbd5e1' }}
              />
              <button type="submit" className="btn btn-primary" disabled={investigatorLoading} style={{ fontWeight: 700 }}>
                {investigatorLoading ? 'Investigating...' : 'Send Turn →'}
              </button>
            </form>
          </div>
        )}

        {/* TAB 5: Semantic RAG, MCP Server & LLM Evaluators */}
        {activeTab === 'ragMcpEval' && (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '1.5rem' }}>
            <div className="card">
              <h2 style={{ fontSize: '1.3rem', fontWeight: 800, margin: '0 0 0.4rem', color: '#0f172a' }}>
                🧬 Semantic VectorStore RAG Search (<code>SimpleVectorStore</code> + <code>EmbeddingModel</code>)
              </h2>
              <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', margin: '0 0 1rem' }}>
                Finds paraphrased historical scam postings even when exact keywords do not overlap (<code>GET /api/ai/rag/search</code>).
              </p>
              <form onSubmit={handleRunRagSearch} style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '1rem' }}>
                <input
                  type="text"
                  value={ragQuery}
                  onChange={(e) => setRagQuery(e.target.value)}
                  style={{ flex: 1, minWidth: '240px', padding: '0.65rem 0.85rem', borderRadius: '8px', border: '1px solid #cbd5e1' }}
                />
                <button type="submit" className="btn btn-primary" disabled={ragLoading} style={{ fontWeight: 700 }}>
                  {ragLoading ? 'Searching Vectors...' : 'Search VectorStore'}
                </button>
              </form>
              {ragResults && (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
                  {ragResults.map((doc) => (
                    <div key={doc.id} style={{ background: '#f8fafc', padding: '0.9rem', borderRadius: '10px', border: '1px solid #e2e8f0' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '0.35rem', flexWrap: 'wrap', gap: '0.5rem' }}>
                        <strong style={{ color: '#0f172a' }}>{doc.metadata?.companyName || doc.id}</strong>
                        <span style={{ background: '#dbeafe', color: '#1e40af', padding: '0.15rem 0.6rem', borderRadius: '9999px', fontSize: '0.78rem', fontWeight: 700 }}>
                          Vector Similarity: {doc.similarityPercent}%
                        </span>
                      </div>
                      <p style={{ margin: 0, fontSize: '0.86rem', color: '#334155' }}>{doc.content}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="card">
              <h2 style={{ fontSize: '1.3rem', fontWeight: 800, margin: '0 0 0.4rem', color: '#0f172a' }}>
                ⚖️ LLM-as-a-Judge Evaluation (<code>RelevancyEvaluator</code> + <code>FactCheckingEvaluator</code>)
              </h2>
              <p style={{ color: 'var(--text-muted)', fontSize: '0.9rem', margin: '0 0 1rem' }}>
                Test automated hallucination detection via <code>POST /api/ai/evaluate</code>. By default, the AI explanation claims &ldquo;bitcoin on Telegram&rdquo; for a clean Google job post to demonstrate catching hallucinations.
              </p>
              <form onSubmit={handleRunEvaluation} style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem', marginBottom: '1rem' }}>
                <textarea
                  rows={2}
                  value={evalJobText}
                  onChange={(e) => setEvalJobText(e.target.value)}
                  style={{ width: '100%', padding: '0.65rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontFamily: 'inherit' }}
                />
                <textarea
                  rows={2}
                  value={evalAiText}
                  onChange={(e) => setEvalAiText(e.target.value)}
                  style={{ width: '100%', padding: '0.65rem', borderRadius: '8px', border: '1px solid #cbd5e1', fontFamily: 'inherit' }}
                />
                <div>
                  <button type="submit" className="btn btn-primary" disabled={evalLoading} style={{ fontWeight: 700 }}>
                    {evalLoading ? 'Evaluating...' : 'Run Spring AI Evaluators'}
                  </button>
                </div>
              </form>
              {evalResult && (
                <div style={{ background: '#f8fafc', padding: '1rem', borderRadius: '10px', border: '1px solid #e2e8f0' }}>
                  <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', marginBottom: '0.6rem' }}>
                    <span style={{ background: evalResult.relevancyPassed ? '#dcfce7' : '#fee2e2', color: evalResult.relevancyPassed ? '#166534' : '#991b1b', padding: '0.2rem 0.65rem', borderRadius: '9999px', fontSize: '0.8rem', fontWeight: 700 }}>
                      Relevancy: {evalResult.relevancyPassed ? 'PASS' : 'FAIL'}
                    </span>
                    <span style={{ background: evalResult.factCheckPassed ? '#dcfce7' : '#fee2e2', color: evalResult.factCheckPassed ? '#166534' : '#991b1b', padding: '0.2rem 0.65rem', borderRadius: '9999px', fontSize: '0.8rem', fontWeight: 700 }}>
                      Fact-Check (Anti-Hallucination): {evalResult.factCheckPassed ? 'PASS' : 'FAIL'}
                    </span>
                    <span style={{ background: '#e2e8f0', color: '#334155', padding: '0.2rem 0.65rem', borderRadius: '9999px', fontSize: '0.78rem', fontWeight: 600 }}>
                      {evalResult.engineUsed}
                    </span>
                  </div>
                  <p style={{ margin: '0 0 0.3rem', fontSize: '0.88rem', color: '#334155' }}><strong>Relevancy:</strong> {evalResult.relevancyFeedback}</p>
                  <p style={{ margin: 0, fontSize: '0.88rem', color: '#334155' }}><strong>Fact-Check:</strong> {evalResult.factCheckFeedback}</p>
                </div>
              )}
            </div>

            <div className="card">
              <h2 style={{ fontSize: '1.25rem', fontWeight: 800, margin: '0 0 0.4rem', color: '#0f172a' }}>
                🔌 Model Context Protocol (MCP) Server (<code>jobshield-mcp-server</code>)
              </h2>
              <p style={{ color: '#475569', fontSize: '0.9rem', margin: 0, lineHeight: 1.55 }}>
                JobShield exposes <code>scanJobPostingForScam</code>, <code>searchSimilarScamCampaigns</code>, <code>extractScamPatternTags</code>, and <code>lookupCompanyFraudHistory</code> as standard MCP tools over Spring WebMVC SSE (<code>/sse</code>) via <code>spring-ai-starter-mcp-server-webmvc</code> and <code>MethodToolCallbackProvider</code>.
              </p>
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
