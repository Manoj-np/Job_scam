# JobShield System Architecture

This document describes the high-level architecture, module decomposition, network topologies, and data flows within **JobShield**.

---

## 1. High-Level Architecture Diagram

```mermaid
graph TD
    Client["User Web Browser / IDE Assistant"]

    subgraph Frontend["Frontend Tier (Vite / React 19)"]
        UI["React SPA (Port 5173)"]
        DemoPage["Interviewer Demo Hub (/demo)"]
        Proxy["Vite Dev Proxy (/api)"]
    end

    subgraph Backend["Backend Tier (Spring Boot 4 / Java 17)"]
        Sec["Spring Security & JWT Filter"]
        JobCtrl["JobController (/api/jobs)"]
        AiCtrl["AiTestController (/api/ai)"]
        MCP["JobShield MCP Server (/sse, /mcp/**)"]
        RAG["Spring AI SimpleVectorStore & EmbeddingModel"]
        Advisor["QuestionAnswerAdvisor"]
        Evaluator["Relevancy & FactChecking Evaluator"]
        ChatMem["JdbcChatMemoryRepository"]
        AIService["GeminiServiceImpl & Local Fallbacks"]
    end

    subgraph Storage["Data Tier (MySQL 8.0 / H2)"]
        DB[("MySQL Database: jobshield_db")]
        UsersTbl[("users Table")]
        JobTbl[("job_analysis Table")]
        CampTbl[("scam_campaign Table")]
        MemoryTbl[("SPRING_AI_CHAT_MEMORY Table")]
    end

    subgraph External["External AI Provider & Clients"]
        Gemini["Google Gemini GenAI API"]
        Claude["Claude Desktop / Cursor IDE (MCP Client)"]
    end

    Client -->|HTTP / React Router| UI
    Claude -->|SSE Transport /sse| MCP
    UI -->|API Calls /api/*| Proxy
    Proxy -->|Reverse Proxy :8081| Sec
    Sec --> JobCtrl
    Sec --> AiCtrl
    Sec --> MCP

    AiCtrl --> RAG
    AiCtrl --> Evaluator
    AiCtrl --> ChatMem
    JobCtrl --> AIService
    JobCtrl --> RAG

    MCP --> JobCtrl
    MCP --> RAG

    AIService -->|HTTPS| Gemini
    RAG --> Advisor
    Advisor --> ChatMem

    UsersTbl --- DB
    JobTbl --- DB
    CampTbl --- DB
    ChatMem --- MemoryTbl
    MemoryTbl --- DB
```

---

## 2. Spring AI 2.0.0 Architecture Additions

### A. Semantic RAG & Vector Search
- **Embedding Model**: Google GenAI `spring-ai-starter-model-google-genai-embedding` with unit-normalized `LocalSemanticEmbeddingModel` (256-dimension cosine similarity).
- **Vector Store**: `SimpleVectorStore` indexing historical scam campaigns and analyzed job listings with metadata tags (`companyName`, `riskScore`, `campaignCode`).
- **Grounding Advisor**: `QuestionAnswerAdvisor` wires vector similarity search directly into `ChatClient` prompts to eliminate ungrounded responses.
- **REST Endpoint**: `GET /api/ai/rag/search?query=...&topK=4`

### B. Persistent JDBC Chat Memory
- **Repository**: `spring-ai-starter-model-chat-memory-repository-jdbc` (`JdbcChatMemoryRepository`).
- **Persistence Target**: `SPRING_AI_CHAT_MEMORY` table in MySQL / H2, automatically created and preserved across restarts.
- **Thread Scoping**: Conversation sessions are deterministically partitioned by user identity: `user:<email>:<sessionId>` (compressed to fit standard 36-character constraints).
- **REST Endpoint**: `GET /api/ai/investigate/sessions` & `POST /api/ai/investigate/chat`

### C. Model Context Protocol (MCP) Server
- **Server Module**: `spring-ai-starter-mcp-server-webmvc` using synchronous WebMVC Server-Sent Events (SSE) transport.
- **Transports**: `/sse` (SSE connection) and `/mcp/message` (JSON-RPC tool execution).
- **Tool Catalog** (`JobShieldMcpTools` via `MethodToolCallbackProvider`):
  1. `scanJobPostingForScam`: Analyzes job posting text for fraud markers and calculates risk score.
  2. `searchSimilarScamCampaigns`: Vector search over known threat campaigns.
  3. `extractScamPatternTags`: Extracts structured threat tags from recruitment copy.
  4. `lookupCompanyFraudHistory`: Cross-references reported complaints and fake recruiter domains.

### D. Automated LLM Evaluation
- **Evaluators**: Spring AI `RelevancyEvaluator` and `FactCheckingEvaluator` combined with high-precision offline grounding.
- **Hallucination Detection**: Extracts cited monetary penalties, contact handles (Telegram, WhatsApp), and payment stipulations (Bitcoin, Wire transfer), verifying each claim exists in the reference context document.
- **REST Endpoint**: `POST /api/ai/evaluate`

---

## 2. Ports & Network Connections

| Port | Service | Protocol | Access / Scope |
| :--- | :--- | :--- | :--- |
| **`5173`** | Vite Dev Server (Frontend) | HTTP | Host / Browser |
| **`8081`** | Spring Boot Tomcat Server | HTTP | Localhost / Internal Proxy |
| **`3306`** | MySQL Server 8.0 | MySQL Native | Localhost (HikariCP pool) |
| **`443`** | Google Gemini API Endpoint | HTTPS | Outbound Internet |

---

## 3. End-to-End Data & Request Lifecycle

### A. Authentication Flow (JWT)
1. User enters credentials at `http://localhost:5173/login`.
2. Frontend dispatches `POST /api/auth/login`.
3. Vite proxies the request directly to `http://localhost:8081/api/auth/login`.
4. Spring Security validates against `users` table via BCrypt.
5. On success, the backend mints a signed JWT containing username and roles (`ROLE_USER`).
6. Frontend stores the token in `localStorage` and includes it in subsequent requests as `Authorization: Bearer <token>`.

### B. Job Analysis Flow (AI Evaluation)
1. User submits raw job text or uploaded job content on `/analyze`.
2. Frontend dispatches `POST /api/jobs/analyze` with JWT in headers.
3. `JwtAuthenticationFilter` validates token signature and injects `SecurityContext`.
4. `GeminiServiceImpl` structures prompt injecting scam detection rules:
   - Upfront payment demands
   - Suspicious external communication channels (Telegram, WhatsApp)
   - Unrealistic compensation / low qualification requirements
   - Domain spoofing indicators
5. Request is dispatched to Google Gemini endpoint over HTTPS.
6. The AI response is parsed into:
   - `riskScore`: integer 0 to 100
   - `riskLevel`: `LOW`, `MEDIUM`, or `HIGH`
   - `reason`: contextual rationale
7. Results are persisted to `job_analysis` linked to `user_id`.
8. Visual payload is returned to the user interface.

---

## 4. Database Schema Structure

### `users`
- `user_id` (BIGINT, Primary Key, Auto-Increment)
- `first_name` (VARCHAR(50), NOT NULL)
- `last_name` (VARCHAR(50), NOT NULL)
- `email` (VARCHAR(100), UNIQUE, NOT NULL)
- `password_hash` (VARCHAR(255), NOT NULL)
- `phone_number` (VARCHAR(50), NULL)
- `role` (VARCHAR(50), NOT NULL)
- `account_status` (VARCHAR(50))
- `email_verified` (BIT(1))
- `created_at` / `updated_at` (DATETIME(6))

### `job_analysis`
- `analysis_id` (BIGINT, Primary Key, Auto-Increment)
- `user_id` (BIGINT, Foreign Key)
- `job_title` (VARCHAR(255))
- `company_name` (VARCHAR(255))
- `salary` (VARCHAR(100))
- `job_description` (TEXT)
- `risk_score` (INT)
- `risk_level` (VARCHAR(20))
- `ai_reason` (TEXT)
- `scam_pattern` (VARCHAR(255))
- `campaign_id` (BIGINT, NULL)
- `created_at` (DATETIME(6))

### `scam_campaign`
- `campaign_id` (BIGINT, Primary Key, Auto-Increment)
- `campaign_name` (VARCHAR(255))
- `company_name` (VARCHAR(255))
- `target_role` (VARCHAR(255))
- `description` (TEXT)
- `reported_count` (INT)
- `status` (VARCHAR(50))
- `created_at` (DATETIME(6))

---

## 5. Security & Resilience Considerations

- **Input Validation**: Jakarta Bean Validation (`@Valid`, `@NotBlank`, `@Size`, `@Email`) prevents malformed data before reaching business layers.
- **Connection Resilience**: HikariCP handles database reconnection and pool leasing automatically.
- **Stateless Session**: The server maintains zero session state in memory, allowing horizontal scaling behind load balancers.
- **Data Protection**: Passwords are hashed with `BCryptPasswordEncoder` (10 rounds standard).
