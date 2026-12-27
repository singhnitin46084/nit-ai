# NIT AI — Personal Multi-AI Assistant

**Version:** `0.1.0`  
**Stack:** Java 25 (LTS) · Spring Boot 4.2.1 · MySQL 8.0 / H2 · Flyway · React 19 + Vite 8 · Playwright

NIT AI is an approval-first personal AI workspace that unifies multi-provider AI chat, image generation & prompt studio, incoming message drafting, and gated outbound channel actions (WhatsApp Business Cloud API & Twilio Voice) behind strict server-side credential isolation and human approval controls.

---

## Key Features

### 1. Multi-Provider AI Chat & Image Prompt Studio
- **Supported Chat & Draft Providers:** OpenAI (ChatGPT), Anthropic (Claude), Google (Gemini), DeepSeek, Perplexity, and NVIDIA NIM (`nvidia/nemotron-3.5-lightning-30b-a3b` with non-thinking fast-response mode).
- **AI Chat Studio:**
  - Multi-turn conversation with quick prompts, file/image attachments, and optional **Web search** context (Tavily integration).
  - **Image Prompt Studio:** Interactive subject/style/lighting/aspect-ratio/negative-prompt builder with live prompt preview, **Edit in Chat**, real image generation (`POST /api/v1/ai/image`), and one-click download.
- **Zero Client-Side Secrets:** All AI provider keys remain in the backend environment (`%LOCALAPPDATA%\NIT-AI\.env` locally or managed secret store in production).

### 2. Approval-First Messaging & Outbound Operations
- **Server-Owned State Machine:** Incoming messages start in `PENDING` (`Needs review`), require an AI or manual draft before `APPROVED`, and can be `REJECTED` or revoked back to `PENDING`.
- **Idempotent Outbound Actions:** WhatsApp and Voice calls require `APPROVED` message status, a valid E.164 international phone number, and a client-supplied `Idempotency-Key`. Ambiguous timeouts transition to `UNKNOWN` for explicit operator reconciliation.
- **Activity & Metrics:** Persisted `activity_events` audit log (without message bodies or recipient numbers) plus authenticated `GET /api/v1/metrics`, public `GET /api/v1/health`, and DB-checked `GET /api/v1/health/ready`.

### 3. Authentication, Security & Rate Limiting
- **Local Development Profile (`local`):** Loopback/LAN-scoped local account registration, sign-in, and password reset stored in `local_accounts` with BCrypt password hashes.
- **Production Profile (`prod`):** Auth0 OIDC PKCE + OAuth2 JWT resource server with scope-based route authorization (`SCOPE_messages:*`, `SCOPE_providers:*`, `SCOPE_channels:*`, `SCOPE_activity:read`) and 5 Auth0 social login options (Google, Microsoft, LinkedIn, GitHub, Facebook).
- **Defense in Depth:** `ApiRateLimitFilter` (IP + endpoint bucket rate limiting with `Retry-After`), CSP/frame-deny/referrer/permissions security headers, RFC 9457 `ProblemDetail` errors with `X-Correlation-ID`, and ECS JSON structured request logging.

### 4. Responsive UI, Theme & Mobile PWA Support
- **Global Theme:** `Auto`, `Light`, and `Dark` theme switcher persisted across reloads, optimized for desktop, tablet, and mobile viewports.
- **Mobile & Link Sharing:** Branded SVG/PNG app icons, `manifest.webmanifest` ("Add to Home Screen"), `apple-touch-icon.png`, and `1200×630` Open Graph (`og:image`) + Twitter Card (`summary_large_image`) share previews.

---

## Repository Structure

```text
Nit.AI/
├── VERSION                          # Current release version (0.1.0)
├── .agents/                         # Antigravity workspace skills & .env secret-guard hook
├── .github/workflows/ci.yml         # Credential-free CI (Maven, Playwright, Vite build)
└── nit-ai-starter/
    ├── backend/                     # Java 25 + Spring Boot 4.2.1 REST API & Flyway migrations (V1–V5)
    ├── frontend/                    # React + Vite SPA, PWA manifest/icons, Playwright E2E & Auth tests
    ├── database/                    # Optional MySQL schema bootstrap & setup guide
    ├── scripts/start-backend.ps1    # Secure PowerShell launcher with .env allowlist validation
    ├── docs/                        # Architecture, API, Security, Operations, Backup & Accessibility docs
    ├── PRD.md                       # Product Requirements Document
    ├── TODO.md                      # Requirement-traceable backlog
    └── CHANGELOG.md                 # Release & change history
```

---

## Quick Start (Windows)

### Prerequisites
- **JDK 25 (LTS)** (`JAVA_HOME` pointing to JDK 25)
- **Maven 3.6.3+**
- **Node.js 22.12+**
- **MySQL 8.0+** *(optional; defaults to persistent local H2 under `%LOCALAPPDATA%\NIT-AI`)*

### 1. Configure Local Secrets (Outside Repo)
```powershell
$configDirectory = Join-Path $env:LOCALAPPDATA 'NIT-AI'
New-Item -ItemType Directory -Force $configDirectory | Out-Null
Copy-Item .\nit-ai-starter\.env.example (Join-Path $configDirectory '.env')
notepad (Join-Path $configDirectory '.env')
```

### 2. Install & Run
```powershell
cd nit-ai-starter
npm ci
npm ci --prefix .\frontend
npm run dev
```
- **Frontend:** `http://127.0.0.1:3000/`
- **Backend API:** `http://127.0.0.1:5000/api/v1/health`

### 3. Run Automated Verification
```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\jdks\jdk-25.0.2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

mvn -f .\nit-ai-starter\backend\pom.xml test
npm test --prefix .\nit-ai-starter\frontend
npm run build --prefix .\nit-ai-starter\frontend
```

---

## Documentation
- [Workspace & Starter Guide](./nit-ai-starter/README.md)
- [Architecture](./nit-ai-starter/docs/architecture.md) · [API Reference](./nit-ai-starter/docs/api.md) · [Security](./nit-ai-starter/docs/security.md)
- [Operations & Alerting](./nit-ai-starter/docs/operations.md) · [Backup & Restore](./nit-ai-starter/docs/backup-and-restore.md) · [Accessibility Review](./nit-ai-starter/docs/accessibility-review.md)
- [Changelog](./nit-ai-starter/CHANGELOG.md) · [Roadmap / TODO](./nit-ai-starter/TODO.md)
