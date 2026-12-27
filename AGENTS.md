# NIT AI Workspace Rules (Antigravity)

This workspace contains the **NIT AI** personal multi-AI assistant (`nit-ai-starter/`), workspace skills (`.agents/skills/` and `.github/skills/`), and Antigravity lifecycle hooks (`.agents/hooks.json`).

## Core Agent Rules

- Follow all rules in [nit-ai-starter/AGENTS.md](./nit-ai-starter/AGENTS.md):
  - Never invent, alter, or present fabricated command output, test results, database rows, provider responses, or completion reports.
  - Run every check before reporting it; record exact commands and observed pass/fail counts.
  - Never read, print, copy, or commit actual `.env` files or credentials. Only `.env.example` may be read or committed.
  - Keep all automated tests offline and mocked (H2 in-memory DB, mocked AI/WhatsApp/Twilio HTTP clients, Playwright route mocks). Never trigger real outbound sends/calls or billable AI requests in tests.

## Toolchain & Environment

- **Java 25 (LTS) is required** for `nit-ai-starter/backend/pom.xml` (`<java.version>25</java.version>`).
  - If `JAVA_HOME` defaults to an older JDK (such as JDK 21), set it before running Maven:
    ```powershell
    $env:JAVA_HOME = "$env:LOCALAPPDATA\jdks\jdk-25.0.2"
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
    ```
- **Canonical Verification Commands** (from `nit-ai-starter/`):
  - Backend tests: `mvn -f .\backend\pom.xml test`
  - Frontend E2E & Auth Playwright tests: `npm test --prefix .\frontend`
  - Frontend production build: `npm run build --prefix .\frontend`
  - Full local dev stack: `npm run dev` (starts Spring Boot on `127.0.0.1:5000` and Vite on `127.0.0.1:3000`).

## Project Skills

Use the project skills in `.agents/skills/` (also mirrored in `.github/skills/`) when working on specific subsystems:
- `nit-ai-secure-env`: Environment variables, `%LOCALAPPDATA%\NIT-AI\.env`, and `start-backend.ps1` allowlist.
- `nit-ai-testing`: Offline backend (JUnit/H2) and frontend (Playwright) testing boundaries and commands.
- `nit-ai-java-backend`: Spring Boot 4.2.1 architecture, security profiles, RFC 9457 errors, approval state machine, and idempotent outbound actions.
- `nit-ai-frontend-dev`: React + Vite UI, `AuthContext.jsx` local/Auth0 boundary, `services/api.js`, and Playwright tests.
- `nit-ai-database-flyway`: Flyway forward-only migrations (`V1`–`V4+`), H2 MySQL mode, and `database/schema.sql`.
