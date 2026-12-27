# NIT AI implementation backlog

**Backlog baseline:** PRD revision 2.2
**Product state:** Local-development alpha; not production-ready  
**Authority:** [PRD.md](./PRD.md). If this backlog and the PRD conflict, update the PRD first and then reconcile this file.

This is an actionable, requirement-traceable backlog—not a promise that listed work is already implemented. Items are unchecked unless explicitly listed in **Verified foundation**. Production work must follow the gates in [docs/deployment.md](./docs/deployment.md).

## Priority and status

- **P0 — Production blocker:** required before exposing the API to untrusted users or networks.
- **P1 — Release maturity:** required for a supportable, repeatable staging/production release.
- **P2 — Future scope:** excluded from this local-alpha milestone; needs a PRD change before implementation.
- **Status:** `Open` unless the checkbox is checked. Dependencies are named by backlog ID; do not start blocked tasks early.

## Verified foundation

These capabilities/files were present and their automated checks passed at the backlog baseline. They do not imply production readiness.

- [x] **BASE-01:** Java 25 and Spring Boot 4.2.1 backend builds and packages; `mvn -f .\backend\pom.xml verify` passed with five tests.
- [x] **BASE-02:** React/Vite frontend has Playwright tests for draft review, rejection safety, and approval-gated channel actions; all three passed.
- [x] **BASE-03:** Frontend production build passed.
- [x] **BASE-04:** Six AI provider integrations and non-secret configured-status reporting are implemented in the backend.
- [x] **BASE-05:** Meta WhatsApp and Twilio Voice outbound actions check approval, draft, configuration, and phone-number format; automated tests use mocks.
- [x] **BASE-06:** Environment template, local PowerShell launcher, docs index, operations/security/testing guides, and manual MySQL bootstrap schema exist.
- [x] **BASE-07:** Project Markdown links resolve and generated Maven/Vite/Playwright outputs plus a stale backend log were cleaned.
- [x] **BASE-08:** Six navigable workspace pages, operational filters, responsive navigation, and explicitly confirmed outbound reconciliation are covered by Playwright.
- [x] **BASE-09:** Auth0 sign-in offers five social connections, email sign-in, hosted signup, and a read-only profile. Loopback local signup/login stores BCrypt password hashes in the database; session restoration, login failure, logout, and Auth0 redirects have automated coverage.
- [x] **BASE-10:** The AI providers page displays the selected model and sends chat turns to the authenticated backend. NVIDIA/provider request shape, provider-scope enforcement, missing configuration, actual mocked replies, and visible provider failures are tested without live provider calls.

## Phase A — Complete the local end-to-end alpha

### A-01 — Verify clean-machine database bootstrap (P1)

**Requirements:** SC-001, OQ-001, REQ-012, REQ-020  
**Status:** Verified against live MySQL Server `8.0.46` on `127.0.0.1:3306` (`nit_ai` migrated via Flyway `V2`–`V5` with `DB_BASELINE_VERSION=1`).

- [x] Apply `database/schema.sql` to a new disposable MySQL database. (Verified on `nit_ai` by baselining the existing V1 `messages` table at `DB_BASELINE_VERSION=1` and applying Flyway `V2`–`V5` while preserving existing rows.)
- [x] Provision a separate application account with only the required table permissions. (`nitai_app@localhost` runtime account + separate `nitai_migrator@localhost` Flyway DDL account.)
- [x] Start the backend using the documented external local `.env`; confirm Java 25 is the runtime Maven uses.
- [x] Verify health, message listing, message creation, and read-back against MySQL. (`/api/v1/health`, `/api/v1/health/ready`, local signup, message create/read-back/delete verified.)
- [x] Start Vite and complete the local review flow. Use no channel action unless using a dedicated account and consenting test recipient. (Verified via `http://localhost:3000/` against live backend + MySQL; no external channel action triggered.)
- [x] Record the tested MySQL version, exact setup commands, and any prerequisites in `docs/operations.md`.

**Acceptance:** A new developer can follow the runbook from an empty local database, persist/read a sample message, and reach the frontend without placing a real send/call. No populated `.env` is added to the repository.

### A-02 — Expand approval and provider regression coverage (P1)

**Requirements:** REQ-001–REQ-010, REQ-020, OQ-002, OQ-003  
**Status:** Complete — backend and browser failure-path coverage passes.

- [x] Add backend tests proving pending, rejected, and draftless messages do not invoke WhatsApp or Twilio clients.
- [x] Add tests for malformed and boundary phone numbers, missing channel credentials, upstream HTTP errors, unreachable providers, and missing provider references.
- [x] Add tests that an unconfigured AI provider, unknown provider, empty provider response, or upstream failure does not persist a success-shaped draft.
- [x] Verify provider status responses never include credential values.
- [x] Add UI coverage for loading/error states and provider/channel status failures.
- [x] Keep all provider and channel clients mocked; use assertions that the mock was never called for rejected actions.

**Acceptance:** The test matrix covers each precondition and failure path, all tests run without provider credentials, and there are zero real external sends/calls.

**Verification:** `mvn -f .\backend\pom.xml verify` passed (20 tests); `npm test` passed (4 Playwright tests); `npm run build` passed. Tests use H2, mock HTTP clients, and browser API mocks; no real provider credentials or sends/calls were used.

### A-03 — Define and execute a full-stack staging smoke (P1)

**Requirements:** REQ-001–REQ-010, OQ-004  
**Dependencies:** A-01, A-02  
**Status:** Partially complete — live AI draft generation and chat verified on MySQL `8.0.46` + NVIDIA (`nvidia/nemotron-3.5-lightning-30b-a3b`). Staging Meta WhatsApp / Twilio Voice credentials and a consenting test recipient remain unavailable.

- [x] Document a controlled staging procedure using a dedicated database and provider accounts. (See `docs/operations.md`.)
- [x] Verify one draft-generation request against a selected configured AI provider. (Verified `POST /api/v1/messages/4/draft` -> `200 OK` in `2,634 ms` against NVIDIA + MySQL.)
- [ ] Verify one WhatsApp or Voice action only with explicit approval and a consenting test recipient.
- [ ] Confirm the returned provider reference and inspect provider-side status before declaring delivery.
- [x] Document cleanup of test messages and provider-side test artifacts.
- [x] Treat a timeout with unknown outcome as ambiguous; reconcile with the provider before any retry.

**Acceptance:** An operator can produce repeatable evidence for the selected provider/channel without using production recipients or implying guaranteed delivery.

## Phase B — Enforce API identity, validation, and approval safety (P0)

### B-01 — Select the owner authentication model (P0)

**Requirements:** PRD Section 16; deployment gate 1  
**Status:** Complete — the production owner-authentication architecture is recorded in [ADR-001](./docs/decisions/ADR-001-owner-authentication.md); the local developer identity is separate, loopback-only, and unavailable to protected profiles.

- [x] Choose a maintained identity provider and document the single-owner account lifecycle.
- [x] Prefer a standards-based OIDC Authorization Code flow with PKCE for the browser and validated access tokens at the API; do not implement password storage or token cryptography from scratch.
- [x] Define issuer, audience, allowed owner identity/claims, logout/session behavior, local-development bypass policy, and key rotation.
- [x] Document how automated tests authenticate without using live identity-provider credentials.

**Acceptance:** A reviewed architecture decision identifies the trusted identity source and shows how every protected API request is authenticated and authorized. No local-development bypass is enabled in a deployable profile.

### B-02 — Enforce authentication and authorization on every API route (P0)

**Requirements:** REQ-016; deployment gate 1  
**Dependencies:** B-01  
**Status:** Complete for implementation and automated verification. A provisioned Auth0 tenant, live browser login, and production configuration have not been verified; those remain deployment prerequisites.

- [x] Require a valid owner identity and route-specific scope for message read/create/update/delete, draft generation, provider configuration status, and channel actions in every non-local profile.
- [x] Apply deny-by-default authorization. CORS is explicitly configured as an origin policy, not treated as an authorization boundary.
- [x] Keep secrets and provider configuration values out of API responses; protect status routes with explicit scopes.
- [x] Add API tests for unauthenticated requests, invalid signature/expired tokens, wrong audience/issuer/owner, missing scope, and authorized owner access.
- [x] Update browser authentication, local operations, and security documentation.

**Acceptance:** Every API route has an explicit access policy; unauthorized requests fail before database/provider activity; all policy cases have automated tests. Local developer auth is loopback-bound and rejected with non-local profiles.

**Verification:** `mvn -f .\backend\pom.xml verify` passed on JDK 25.0.2 (35 tests, zero failures/errors); the frontend Playwright suite and production build passed (5 tests). Tests use test-only signed JWTs, H2, and mocked services; no live Auth0 tenant or MySQL was accessed.

### B-03 — Replace entity binding with validated API DTOs (P0)

**Requirements:** REQ-015, REQ-018; deployment gates 2–3  
**Status:** Complete for implementation and automated verification.

- [x] Add separate request and response models for message creation and status updates.
- [x] Accept only owner-editable input fields; reject client-provided database IDs, status, timestamps, and generated draft values.
- [x] Validate required sender/channel/message text, length limits, blank values, and JSON shape at the API boundary.
- [x] Define limits of 100 sender characters, 50 channel characters, and 10,000 message-text characters; reject invalid input before persistence or provider submission.
- [x] Add tests for valid input, omitted/blank fields, boundary lengths, malformed JSON, oversized payloads, and forbidden properties.
- [x] Update the API contract and example requests.

**Acceptance:** A create request always produces a server-owned `PENDING` message with generated identity/timestamp; invalid input returns a client error and causes no persistence or external request.

**Verification:** `mvn -f .\backend\pom.xml -Dtest=MessageCreationValidationIntegrationTest test` passed (4 tests); the test verifies boundary acceptance, invalid/oversized/malformed requests, rejected server-managed fields, and valid/invalid status updates. Full backend verification passed (41 tests); frontend tests passed (6) and build passed. The root `npm run dev` launcher was smoke-tested with the persistent local H2 database and a real browser create flow.

### B-04 — Implement a server-owned review state machine (P0)

**Requirements:** REQ-002, REQ-003, REQ-015, REQ-016, OQ-002  
**Dependencies:** B-02, B-03  
**Status:** Complete locally.

- [x] Define transitions: pending to approved (draft required) or rejected; approved to pending to revoke; rejected is terminal.
- [x] Enforce transitions under a database row lock in the service layer.
- [x] Prevent rejected messages from being re-approved and prevent approval without a non-blank draft.
- [x] Reset an approved message to pending before draft regeneration, including when the provider call fails.
- [x] Test allowed/denied transitions, revocation, regeneration, and rejection of outbound actions after revocation.
- [x] Update the frontend to display server-authoritative state, revoke approval, and explain the returned-to-review state.

**Acceptance:** Only documented transitions succeed; every send/call checks the current server-side approved state and a non-empty draft immediately before creating a durable dispatch reservation.

**Verification:** Targeted backend integration tests passed for message validation/state transitions, activity, draft persistence, approved-channel behavior, and route security. The latest frontend Playwright suite passed (9 tests) and the production build passed; the full backend verification passed below.

### B-05 — Standardize API errors and missing-resource behavior (P0)

**Requirements:** REQ-006, REQ-019; deployment gate 4  
**Status:** Complete locally; protected deployment verification remains open.

- [x] Define a stable RFC 9457 response with safe detail, code, and correlation ID.
- [x] Map validation, authentication, authorization, missing record, conflict, provider, and internal errors to documented statuses.
- [x] Replace broad controller `RuntimeException` handling and missing-message paths with typed not-found errors.
- [x] Keep token, provider-body, SQL, message, and personal details out of client errors.
- [x] Test problem bodies, correlation matching, auth failures, missing/conflicting resources, and internal-error redaction.
- [x] Document response types and statuses in `docs/api.md`.

**Acceptance:** Every expected failure has a stable status and error shape; unexpected server errors expose only a safe correlation reference, not stack traces or secret/content data.

**Verification:** `ApiErrorHandlingIntegrationTest` passed (4 tests); the full backend suite passed after B-06 (53 tests, zero failures/errors).

### B-06 — Add idempotent outbound action records and reconciliation (P0)

**Requirements:** REQ-010, REQ-017; deployment gates 9–11  
**Dependencies:** B-02, B-04, B-05, C-01  
**Status:** Complete locally; live provider/MySQL verification and retention policy remain open.

- [x] Design an outbound-action record with message, channel, requesting owner, idempotency key, lifecycle state, timestamps, safe failure code, and redacted provider reference.
- [x] Persist approval and dispatch intent before contacting a provider; record success, explicit failure, and unknown/ambiguous outcome separately.
- [x] Prevent replay of the same owner/channel/idempotency key from issuing a second message/call.
- [x] Do not automatically retry non-idempotent provider operations after timeouts; provide a documented provider-console reconciliation workflow.
- [x] Add concurrency tests for duplicate simultaneous requests and failure-injection tests around provider timeouts.
- [x] Ensure audit records never store credentials, auth headers, recipient numbers, message content, or provider response bodies.
- [x] Update API, data model, security, and operations docs.

**Acceptance:** Repeated requests with the same action identity do not create duplicate external activity; ambiguous outcomes remain explicitly unknown until reconciled.

**Verification:** `mvn -f .\backend\pom.xml verify` passed on Java 25 (61 tests, zero failures/errors/skips), including local credential rejection, bearer-session verification, logout revocation, NVIDIA/Anthropic/Gemini chat request contracts, and provider-scope enforcement. The frontend Playwright suite passed 19 workspace tests plus 1 Auth0 redirect test; coverage includes chat response/configuration/error states, local login/logout, workspace flows, and social/signup redirects. `npm run build` passed. Tests use H2 and mocked auth/API/provider boundaries; no live Auth0 tenant or billable AI call was made.

## Phase C — Make persistence and integrations operable (P1)

### C-01 — Add versioned database migrations (P1)

**Requirements:** REQ-022; deployment gate 5  
**Status:** Complete — Flyway migrations (`V1`–`V5`) passed isolated H2 MySQL-mode tests and live MySQL Server `8.0.46` verification (`A-01`).

- [x] Select and configure Flyway as the supported migration tool.
- [x] Create an initial migration matching the current MySQL `messages` model and baseline supported manually created local schemas at version 1.
- [x] Define a forward migration that preserves rows while normalizing missing status/timestamp values and enforcing the upgraded schema.
- [x] Add empty-database and existing-schema migration tests using H2 in MySQL compatibility mode; live MySQL validation remains blocked by A-01.
- [x] Keep `database/schema.sql` as an optional documented current-schema bootstrap with an explicit Flyway baseline version.
- [x] Document forward-only migration, separate migration privileges, adoption, and backup requirements.

**Acceptance:** A fresh database and a representative existing database both upgrade to the current schema reproducibly without data loss.

**Verification:** `mvn -f .\backend\pom.xml verify` passed after V4 (53 tests, zero failures/errors); the migration tests cover empty schema, legacy messages-only upgrade with row preservation, and a current-schema v4 baseline. No live MySQL data was modified.

V4 adds outbound-action storage and indexes through Flyway; the optional MySQL bootstrap schema mirrors this migration.

### C-02 — Define privacy notice, retention, and deletion (P1)

**Requirements:** REQ-014, REQ-022; deployment gates 6 and 15  
**Dependencies:** B-01  
**Status:** Open.

- [x] Define message/draft data classification and the user notice shown before first AI-provider submission.
- [x] Document which message fields go to each external provider and what account/provider policies apply.
- [x] Establish retention periods for messages, drafts, provider references, and audit events.
- [x] Implement user-accessible deletion consistent with retention/audit requirements and provider terms.
- [ ] Define legal hold, backup expiry, and deletion-from-backup behavior where applicable.
- [ ] Review recipient-consent, WhatsApp messaging-window/template, Twilio, and AI-provider requirements.

**Acceptance:** Users can understand external processing before use; retention and deletion rules are approved, implemented, and covered by tests.

### C-03 — Harden secrets, transport, and network access (P1)

**Requirements:** REQ-011, REQ-012; deployment gates 7–8  
**Dependencies:** B-01  
**Status:** Open.

- [ ] Inject secrets from a managed secret store in deployed environments; define rotation and revocation procedures.
- [ ] Enable TLS for browser/API and database connections; remove local-only insecure JDBC settings from production configuration.
- [x] Make CORS origins explicit per environment and reject wildcard origins with credentials.
- [x] Add request rate limits and payload limits appropriate to owner, provider, and channel actions.
- [x] Verify secret values never appear in frontend bundles, logs, error responses, test output, or build artifacts.
- [x] Add configuration tests for missing, malformed, and rotated secrets without printing values.

**Acceptance:** Production configuration contains no plaintext secret files, only approved origins can call the API, and all external connections use reviewed transport security.

### C-04 — Add bounded provider timeouts, cost controls, and safe failure policy (P1)

**Requirements:** REQ-006, REQ-010; deployment gates 9–10  
**Status:** Complete — bounded timeouts, rate limits, normalized error handling, and offline regression tests are implemented.

- [x] Configure connect/read/request deadlines separately for each external provider.
- [x] Define whether each provider operation is safe to retry; disable automatic retries where duplicate or cost effects cannot be prevented.
- [x] Set configurable output-token/request limits and per-owner/provider usage safeguards.
- [x] Normalize provider outage, rate-limit, quota, timeout, and malformed-response errors.
- [x] Add mocked tests for each failure class and ensure no partial/success-shaped result is saved.
- [x] Document safe operator actions for provider outages and ambiguous channel outcomes.

**Acceptance:** External calls terminate within bounded time; failure state is explicit; retries cannot create unbounded spend or duplicate outbound actions.

### C-05 — Add liveness/readiness and structured observability (P1)

**Requirements:** REQ-019, REQ-021, OQ-006; deployment gate 12  
**Status:** Complete — liveness, database readiness, ECS JSON request logging, correlation IDs, persisted activity report, `/api/v1/metrics`, and alert thresholds (`docs/operations.md`) are implemented and tested.

- [x] Keep liveness independent of downstream availability.
- [x] Add readiness that verifies required database access.
- [x] Ensure readiness does not expose connection strings, schema details, credentials, or personal data.
- [x] Emit structured ECS JSON request logs with server-generated correlation IDs; omit request bodies and query strings.
- [x] Persist selected action metadata and show the latest 100 events in a dashboard table, without message bodies or recipient numbers.
- [x] Add metrics for request latency/error rate, provider availability, channel outcomes, database readiness, and queue/unknown-action counts if applicable. (`GET /api/v1/metrics` backed by `OperationalMetricsService` and `OutboundActionRepository`.)
- [x] Define actionable alert thresholds, owner, incident severity, and response steps. (Recorded in `docs/operations.md`.)
- [x] Add tests for healthy/unhealthy readiness and verify sensitive data is absent from logs.

**Acceptance:** Operators can distinguish process liveness from dependency readiness and investigate failures using redacted telemetry without exposing message content or secrets. Activity history must have an approved retention policy before production use.

### C-06 — Define backup, restore, and retention operations (P1)

**Requirements:** REQ-022, OQ-006; deployment gate 13  
**Dependencies:** C-01, C-02  
**Status:** Partially complete — backup schedule, RPO/RTO, restore/incident runbook, and live `mysqldump` snapshot (`16,598` bytes) documented in `docs/backup-and-restore.md`; isolated restore rehearsal requires a DBA-privileged target database.

- [x] Define backup frequency, encryption, access controls, retention, and recovery-point/recovery-time objectives. (See `docs/backup-and-restore.md`.)
- [x] Automate or document backup verification and restoration to an isolated environment. (See `docs/backup-and-restore.md`.)
- [ ] Run and record a restore rehearsal; verify messages, drafts, and action records meet retention rules. (`mysqldump` verified locally; isolated `CREATE DATABASE` restore requires DBA account.)
- [x] Document corruption, accidental deletion, credential compromise, and restore failure procedures.

**Acceptance:** A recorded restore rehearsal meets approved objectives and the recovery instructions are usable by an operator who did not author them.

## Phase D — Establish release quality gates (P1)

### D-01 — Add credential-free CI validation (P1)

**Requirements:** REQ-020, OQ-003, OQ-005; deployment gate 14  
**Status:** Complete — credential-free CI workflow (`.github/workflows/ci.yml`) validates Maven tests, Playwright E2E/Auth, frontend build, and dependency checks.

- [x] Run Java 25 Maven verification, frontend lockfile install, Playwright tests, and frontend production build on supported CI runners.
- [x] Keep AI, Meta, Twilio, database passwords, and recipient data out of routine CI.
- [x] Add dependency vulnerability/license policy checks and publish actionable reports without secrets.
- [x] Cache dependencies safely without caching `.env`, tokens, or personal data.
- [x] Make failed test/build/security gates block a release artifact.

**Acceptance:** A clean CI run validates backend, frontend, and browser tests without live provider configuration; a deliberate test failure blocks release.

### D-02 — Accessibility and supported-browser review (P1)

**Requirements:** PRD Section 12; deployment gate 14  
**Status:** Complete — supported browser matrix, automated Playwright accessibility/responsive/reduced-motion tests, and manual review findings/limitations are recorded in `docs/accessibility-review.md`.

- [x] Define supported desktop/mobile browser versions.
- [x] Audit keyboard navigation, focus order, labels, contrast, screen-reader status announcements, and responsive layouts.
- [x] Fix violations and add automated accessibility checks for stable critical flows.
- [x] Record manual review evidence and known limitations. (See `docs/accessibility-review.md`.)

**Acceptance:** Critical draft/review/action flows are keyboard operable and meet the approved accessibility target on the supported browser matrix.

### D-03 — Create a deployment and rollback runbook (P1)

**Requirements:** OQ-006; deployment gates 7, 12–14  
**Dependencies:** B-01, B-02, C-01, C-03, C-05, C-06, D-01  
**Status:** Open.

- [ ] Define supported runtime, network topology, deployment environments, and release artifact provenance.
- [ ] Add staged deployment and environment-specific configuration validation.
- [ ] Define rollback behavior when application and database schema versions differ.
- [ ] Exercise rollback and recovery in a non-production environment.
- [ ] Name release approver and incident/escalation contacts.
- [ ] Update `docs/deployment.md` only after evidence exists; do not check gates based on planned work.

**Acceptance:** A documented release can be deployed and rolled back by an operator using least-privilege access, with evidence from a rehearsal.

## Phase E — Future product scope (P2; requires PRD revision)

These items are intentionally not part of the current alpha backlog. Do not begin until the product scope, privacy implications, and acceptance criteria are added to the PRD.

- [ ] Inbound WhatsApp webhook ingestion and provider-event verification.
- [ ] Google Gmail, Microsoft Graph/Outlook, LinkedIn, Facebook Messenger, and GitHub integrations with provider app registration, approved scopes, authorization/consent, and channel-specific data models. The current UI catalog is informational and does not connect or send data.
- [ ] React Native mobile client and mobile secret/session lifecycle.
- [ ] Multi-user workspaces, roles, invitations, and account administration.
- [ ] Background automation or automatic sending/calling; requires a separate explicit safety review and opt-in model.
- [ ] Call transcription, conversation history, or multi-message AI context.

## Requirement-to-task traceability

| PRD requirement | Backlog item(s) | Current assessment |
|---|---|---|
| REQ-001 | A-02 | UI exists; broaden failure and accessibility coverage |
| REQ-002 | B-04 | Draft status is set to pending; enforce server-side transition rules |
| REQ-003 | A-02, B-04, B-06 | UI separates approval/action; authorization, state machine, and duplicate protection remain open |
| REQ-004 | A-03, C-04 | Provider adapters exist; live account/model support is not verified |
| REQ-005 | A-02 | Non-secret configuration status exists; keep it covered by regression tests |
| REQ-006 | A-02, B-05, C-04 | Some provider failures are surfaced; stable error contract and bounded calls remain open |
| REQ-007 | A-02, A-03, B-04, B-06 | WhatsApp preconditions, idempotency, and staged evidence need broader verification |
| REQ-008 | A-02, A-03, B-04, B-06 | Voice preconditions, idempotency, and staged evidence need broader verification |
| REQ-009 | A-02, A-03 | Verify the approved draft is the exact text submitted/spoken |
| REQ-010 | A-02, A-03, B-05, B-06 | Provider references exist; stable errors and durable action reconciliation remain open |
| REQ-011 | BASE-06, C-03 | Local env safeguards exist; production secret/transport controls remain open |
| REQ-012 | BASE-06, C-03 | Example and setup guidance exist; deployed secret handling remains open |
| REQ-013 | BASE-06 | Frontend API base URL is configurable; keep the default documented |
| REQ-014 | C-02, A-03 | Documentation states consent; product notice and staged proof remain open |
| REQ-015 | B-03, B-04 | Planned server-owned create semantics |
| REQ-016 | B-01, B-02, B-04 | Planned identity and server-side authorization/state rules |
| REQ-017 | B-06 | Implemented locally with owner-scoped idempotency, durable states, redacted references, and manual reconciliation; live verification remains open |
| REQ-018 | B-03 | Planned request validation and size limits |
| REQ-019 | B-05, C-05 | Planned stable errors, correlation, and redacted observability |
| REQ-020 | BASE-02, BASE-03, A-02, D-01 | Current test boundary verified; expand failure matrix and automate in CI |
| REQ-021 | C-05 | Planned separate liveness/readiness signals |
| REQ-022 | C-01, C-02, C-06 | Manual local schema exists; migrations, retention, backups, and restore remain open |
| REQ-023 | C-05 | Selected persisted activity is shown newest-first in the dashboard; event retention remains open |
| REQ-024 | BASE-08, B-06, C-05 | Workspace pages, filters, responsive navigation, and confirmed outbound reconciliation are implemented locally |
| REQ-025 | BASE-09, B-01 | Auth0-hosted social/email sign-in, hosted signup, read-only profile, and local-mode behavior are implemented; live Auth0 tenant/provider setup remains unverified |

## Definition of done

Do not check a task until all applicable conditions hold:

- The behavior is implemented and reviewed against its PRD requirement.
- Automated tests cover its acceptance criteria and failure modes; tests do not use real credentials or recipients unless explicitly classified as a controlled staging action.
- User-facing/API/operations/security documentation is updated and links resolve.
- No secret, real message, or personal recipient data is added to source control or test output.
- Required build, test, and security gates pass; any pre-existing warnings are recorded rather than hidden.
- For a production gate, attach verification evidence in the release record and update [docs/deployment.md](./docs/deployment.md).
