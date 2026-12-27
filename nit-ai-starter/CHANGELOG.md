# Changelog

Notable changes to NIT AI are recorded here.

## [0.1.0] - 2026-12-27

### Added
- Live MySQL Server 8.0.46 integration with Flyway `V1`–`V5` adoption and separate runtime (`nitai_app`) / migration (`nitai_migrator`) accounts.
- `GET /api/v1/metrics` (`OperationalMetricsService` + `MetricsController`) tracking HTTP latency/error rates, AI provider call outcomes, database readiness, and outbound channel counts, plus alert thresholds in `docs/operations.md`.
- `AiChatController` (`/api/v1/ai/chat`, `/api/v1/ai/image`), Image Prompt Studio, Tavily web-search context, and NVIDIA Nemotron non-thinking fast-response mode.
- Local password reset (`/api/v1/auth/local/reset-password`), `ApiRateLimitFilter`, global Light/Dark/Auto theme, mobile PWA icons/manifest (`manifest.webmanifest`, `apple-touch-icon.png`), and Open Graph / Twitter share preview (`og-preview.png`).
- Backup/restore runbook (`docs/backup-and-restore.md`), privacy/retention policy (`docs/privacy-and-retention.md`), and accessibility review (`docs/accessibility-review.md`).
- Credential-free GitHub Actions CI workflow (`.github/workflows/ci.yml`).

## [Unreleased]

### Added
- Draft-provider support for NVIDIA NIM alongside OpenAI, Anthropic, Gemini, DeepSeek, and Perplexity.
- Approval-gated WhatsApp Business and Twilio Voice actions.
- Local environment template and PowerShell backend launcher with variable allowlisting and placeholder checks.
- Product requirements, project-specific testing/security skills, and automated test coverage.
- Java 25 LTS runtime configuration.
- Local MySQL bootstrap schema and operational, API, architecture, security, testing, and deployment documentation.
- Prioritized implementation backlog traced to PRD requirements.
- Versioned Flyway migrations with legacy-schema adoption and data-preserving normalization.
- Project agent rules that prohibit fabricated results and require explicit mock/live evidence boundaries.
- Antigravity workspace environment configuration (`.agents/hooks.json` secret-env guard, `.agents/skills.json`, root `AGENTS.md`/`GEMINI.md`, VS Code Java 25 runtime settings, and project skills for backend, frontend, database/Flyway, testing, and secure-env).
- Layered `.env` / `.env.<profile>` loading, `${VAR:-default}` interpolation, cache/data directory provisioning (`NIT_AI_DATA_DIR`, `NIT_AI_CACHE_DIR`), connection pool/cache/observability variables, and redacted startup summary in `scripts/start-backend.ps1`.

### Security
- Backend credentials remain server-side; local secrets are excluded from Git.
- Added `PreToolUse` `.env` secret guard hook in `.agents/hooks.json`.
- Backend credentials remain server-side; local secrets are excluded from Git.
- Local development instructions direct secrets outside synced project folders.
- Documentation explicitly marks the unauthenticated local alpha as not production-ready and records its release blockers.
- Database runtime and migration identities are separated; Flyway credentials are required by the backend launcher.

### Changed
- Updated the Spring Boot documentation baseline to 4.2.1.
- MySQL schema validation now runs through Flyway migrations before Hibernate validates entity mappings.
- Replaced frontend setup guidance that could drift from the lockfile with `npm ci`.
- Added ignore rules for generated backend logs.
- Fixed HTML5 username `pattern` regex in `frontend/src/auth/AuthContext.jsx` (`[A-Za-z0-9._-]{3,64}`) so hyphenated usernames are accepted on local login/signup.
- Updated `ApiSecurityIntegrationTest` CORS test origin to `http://localhost:3000` to match `application-test.properties`.
