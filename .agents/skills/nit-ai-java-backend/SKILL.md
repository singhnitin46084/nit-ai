---
name: nit-ai-java-backend
description: >-
  Use this skill when modifying the Java 25 Spring Boot 4.2.1 backend in
  nit-ai-starter/backend, including controllers, security, state transitions,
  RFC 9457 errors, AI providers, or outbound channel actions.
---

# NIT AI Java Backend Development

Use this skill when working on `nit-ai-starter/backend/`.

## Architecture & Key Patterns

- **Runtime & Build:** Java 25 (LTS), Spring Boot 4.2.1 (`nit-ai-starter/backend/pom.xml`). Ensure `JAVA_HOME` points to JDK 25 (`%LOCALAPPDATA%\jdks\jdk-25.0.2`).
- **Security Profiles (`SecurityConfiguration.java`):**
  - `local` profile: Loopback-only (`127.0.0.1` / `::1`) enforced by `requireLoopbackOnlyForLocalProfile`; uses `LocalDevelopmentBearerFilter` and `/api/v1/auth/local/{login,register,session,logout}` backed by `LocalAccount` (BCrypt).
  - Non-local profiles (`!local`): OAuth2 Resource Server JWT (`ownerJwtDecoder`) validating issuer, audience, and `ownerSubject` with route-specific `SCOPE_*` authorities (`messages:read`, `messages:write`, `messages:draft`, `messages:review`, `messages:delete`, `providers:read`, `providers:chat`, `channels:read`, `channels:send`, `activity:read`).
  - CORS: Explicit origins via `app.cors.allowed-origins` (`http://localhost:3000` in `application-test.properties`). Wildcards (`*`) are rejected.
- **DTOs & Validation:** Controllers accept validated request DTOs (`CreateMessageRequest`, `UpdateMessageStatusRequest`, `ReconcileOutboundActionRequest`) and return response DTOs (`MessageResponse`, `OutboundActionResponse`, `ActivityEventResponse`). Unknown JSON properties fail deserialization (`spring.jackson.deserialization.fail-on-unknown-properties=true`).
- **Approval State Machine (`MessageService`):**
  - Transitions: `PENDING` -> `APPROVED` (requires non-blank draft) or `REJECTED`; `APPROVED` -> `PENDING` (revoke); `REJECTED` is terminal.
  - Enforced under database row lock; draft regeneration resets `APPROVED` to `PENDING` before calling the provider.
- **Idempotent Outbound Actions (`OutboundAction`):**
  - Persist dispatch intent before calling Meta WhatsApp or Twilio Voice; record `SUCCEEDED`, `FAILED`, or `UNKNOWN` (timeout/ambiguous) without auto-retrying non-idempotent calls.
- **RFC 9457 Errors (`ApiExceptionHandler`):**
  - Return `ProblemDetail` with safe `detail`, `code`, and `correlationId` (`X-Correlation-ID` header). Never leak stack traces, tokens, SQL, or provider response bodies.

## Verification

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\jdks\jdk-25.0.2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -f nit-ai-starter/backend/pom.xml test
```
