---
name: nit-ai-testing
description: >-
  Use this skill when running or maintaining safe offline tests for the NIT AI
  Java 25 Spring Boot backend and React/Vite frontend.
---

# NIT AI Offline Testing

Use this skill when validating changes to the NIT AI backend or frontend.

## Safety and Test Boundaries

- Never open, print, copy, or commit `.env` or other credential files.
- Use fake test keys and stub/mock all AI, Meta WhatsApp, and Twilio HTTP requests. Tests must never contact real providers or incur charges.
- Use isolated in-memory persistence (H2 `MODE=MySQL` in `application-test.properties`) for backend tests and Playwright route mocks (`tests/e2e/fixtures.js`) for frontend tests.
- Never claim live-provider or live-MySQL behavior was tested when external calls were mocked.

## Toolchain Prerequisite (Java 25)

`nit-ai-starter/backend/pom.xml` targets Java 25 (`<java.version>25</java.version>`). If `JAVA_HOME` in your shell points to an older JDK (such as JDK 21), set it to JDK 25 before running Maven:

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\jdks\jdk-25.0.2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

## Canonical Commands

From `nit-ai-starter/`:

1. **Backend JUnit/Spring Boot tests (H2 + MockMvc + Mockito):**
   ```powershell
   mvn -f .\backend\pom.xml test
   ```
2. **Frontend Playwright E2E + Auth tests:**
   ```powershell
   npm test --prefix .\frontend
   ```
   This runs both `playwright test` (`tests/e2e/`) and `playwright test --config=playwright.auth.config.js` (`tests/auth/`).
3. **Frontend production build:**
   ```powershell
   npm run build --prefix .\frontend
   ```

## Acceptance

- Maven tests (`mvn -f .\backend\pom.xml test`) exit with code 0 and zero failures/errors/skips.
- Playwright suites (`npm test --prefix .\frontend`) exit with code 0.
- Frontend production build (`npm run build --prefix .\frontend`) succeeds.
- Report exact commands, exit codes, and observed pass/fail/skip counts.
