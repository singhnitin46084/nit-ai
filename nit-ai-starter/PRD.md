# NIT AI Personal Assistant — Product Requirements

**Status:** Living draft — local-development alpha  
**Audience:** Product, design, engineering, and QA  
**Product scope:** Local-development personal assistant for drafting and manually sending approved replies

**Document baseline:** Revision 2.2 · 2026-12-27  
**Normative language:** MUST/SHOULD/MAY describe product requirements, not a claim that the current prototype already implements them. Current gaps and release gates are listed in Section 12.

## 1. Product summary

NIT AI helps one individual review incoming messages, create a suggested reply with a selected AI provider, and decide whether to approve, reject, or explicitly send the approved draft. The product prioritizes user control: AI generation does not itself send a message or place a call.

## 2. Problem and goals

People who manage messages across channels want help composing replies without surrendering control over what is sent. The product should:

- Reduce the effort of composing a polite, context-aware reply.
- Let the user choose among supported AI providers.
- Keep provider credentials on the backend and out of the browser.
- Require explicit approval before an external message or call.
- Make provider/channel setup state and operational errors understandable.

## 3. Users

- **Personal workspace owner:** the single local user who configures integrations, reviews messages, and approves or rejects drafts.
- **Message recipient:** a person contacted only after the workspace owner explicitly approves and initiates the send or call.

## 4. Scope baseline

- **Discovery method:** Review of the current workspace README, backend controllers/services/configuration, message entity, and frontend dashboard/API client.
- **Total functional domains found:** 4 (message inbox/status, AI draft generation, outbound messaging/calling, local setup/configuration).
- **Domains in scope:** 4. Gmail, LinkedIn, mobile applications, multi-user accounts, and automatic sending/calling are excluded from this milestone.

## 5. User scenarios and testing

### Story 1 — Review and control a reply (Priority: P1)

As the workspace owner, I want to inspect a message and its draft and explicitly approve or reject it so that no AI-generated response is sent without my decision.

**Why this priority:** Prevents unintended external communication and establishes the primary user-control boundary.

**Independent test:** Load a message, generate a draft, approve it, and verify that no external action occurs until a separate send or call action is explicitly selected.

**Acceptance scenarios:**

1. **Given** a message without a draft, **When** the owner opens it, **Then** the incoming content and a clear draft-generation action are shown.
2. **Given** a message with a draft, **When** the owner approves it, **Then** it is marked approved and no message is sent automatically.
3. **Given** a pending message, **When** the owner rejects it, **Then** it is marked rejected and cannot be sent or called through the approval-gated actions.

### Story 2 — Generate a reply with a chosen AI provider (Priority: P1)

As the workspace owner, I want to select a configured AI provider and generate a concise reply so that I can choose which service processes message content.

**Why this priority:** Draft generation is the core productivity value.

**Independent test:** Configure one provider key, select it, and generate a draft; repeat with an unconfigured provider and verify a clear setup error.

**Acceptance scenarios:**

1. **Given** a configured provider and an incoming message, **When** the owner requests a draft, **Then** a reply is returned and the message remains pending review.
2. **Given** a provider with no key configured, **When** the owner requests a draft from it, **Then** no draft is fabricated and the user is told which server-side key is missing.
3. **Given** the provider returns an error or empty response, **When** generation completes, **Then** the user receives a failure and no success-shaped draft is saved.

### Story 3 — Send an approved reply through WhatsApp (Priority: P2)

As the workspace owner, I want to send an approved draft to a number I enter so that I can deliberately deliver the reviewed response through WhatsApp.

**Why this priority:** Adds an external channel while preserving explicit user intent.

**Independent test:** Verify that a pending/rejected message cannot send, a valid approved draft and international-format recipient can request a send, and missing credentials produce a setup error.

**Acceptance scenarios:**

1. **Given** an approved message with a draft and configured Meta WhatsApp credentials, **When** the owner enters a recipient and selects Send WhatsApp, **Then** the backend submits that draft and returns the provider message reference.
2. **Given** an unapproved or draftless message, **When** a send is attempted, **Then** the action is rejected without contacting Meta.
3. **Given** a malformed phone number or missing channel credentials, **When** a send is attempted, **Then** the request fails clearly without reporting a successful send.

### Story 4 — Call and read an approved reply (Priority: P2)

As the workspace owner, I want to place an explicit call to a number I enter and have the approved draft read aloud so that a reviewed response can be delivered by voice.

**Why this priority:** Extends approved communication to voice while keeping the action user-initiated.

**Independent test:** Verify the call is disabled or rejected without required credentials, recipient, approved status, and non-empty draft; verify a configured request returns a call reference.

**Acceptance scenarios:**

1. **Given** an approved message with a draft and configured Twilio credentials, **When** the owner enters a recipient and selects Call and read draft, **Then** Twilio is asked to place the call and speak the draft.
2. **Given** any prerequisite is missing, **When** a call is requested, **Then** the action fails with an explanatory error and is not represented as successful.
3. **Given** a draft containing XML-special characters, **When** the call is created, **Then** the spoken text remains escaped as data rather than changing the call markup.

### Story 5 — Configure and start the local application (Priority: P1)

As a developer or workspace owner, I want a safe environment-variable template and repeatable setup instructions so that I can configure local services without committing secrets.

**Why this priority:** The application cannot be reliably run or safely integrated without a clear setup path.

**Independent test:** Copy the example environment file, configure local database credentials, run the documented startup commands, and verify backend health and frontend reachability.

**Acceptance scenarios:**

1. **Given** the example configuration and required local dependencies, **When** the owner follows setup instructions, **Then** the frontend and backend start using documented addresses.
2. **Given** provider/channel keys are omitted, **When** the application starts, **Then** it remains possible to inspect configuration status and the keys are not exposed to the browser.
3. **Given** a populated local environment file, **When** repository changes are reviewed, **Then** the local secrets file is ignored and only the placeholder example is shareable.

### Story 6 — Navigate workspace operations (Priority: P1)

As the workspace owner, I want clear pages for messages, provider/channel status, unresolved sends, and activity so that I can find routine and operational work without scanning one long dashboard.

**Independent test:** Visit every workspace page, apply its filters, and reconcile a mocked unknown outcome only after confirming the provider console was checked.

**Acceptance scenarios:**

1. **Given** the workspace is loaded, **When** the owner uses the primary navigation or a dashboard shortcut, **Then** the selected page is shown and its navigation item is identified as current.
2. **Given** messages, providers, unresolved actions, or activity exist, **When** the owner applies a page filter, **Then** only matching records are shown.
3. **Given** an outbound action has an unknown outcome, **When** the owner has not confirmed checking the provider console, **Then** reconciliation is unavailable; after confirmation the recorded result is shown without another provider request.

### Story 7 — Sign in and view an account profile (Priority: P1)

As a workspace owner, I want to sign in with a supported identity provider or an email account and view my identity profile so that access and account details are managed through a trusted identity service.

**Independent test:** Verify Auth0 social/email/signup redirect intent with mocked Auth0 endpoints, and verify local credential rejection, successful login, session restoration, protected API access, and logout with isolated test data.

**Acceptance scenarios:**

1. **Given** the Auth0 tenant and connections are configured, **When** an unauthenticated owner opens the branded public sign-in page, **Then** Google, Microsoft, LinkedIn, GitHub, Facebook, and email options are shown.
2. **Given** an owner signs in, **When** they open Profile & account, **Then** the app displays available Auth0 profile claims and offers sign-out without storing a password or client secret.
3. **Given** the app runs in its loopback-only local profile without Auth0 configuration, **When** the developer signs in with the local account, **Then** API access is granted only through an expiring local bearer session and logout revokes that session.
4. **Given** a social or newly registered identity differs from the backend-authorized owner, **When** it requests workspace data, **Then** owner authorization remains enforced; signup alone MUST NOT grant access.

### Story 8 — Chat with a configured AI model (Priority: P1)

As a workspace owner, I want to ask the selected configured AI model questions and see its response below the model configuration so that I can use NIT AI as an assistant, not only for message drafts.

**Independent test:** With the NVIDIA provider HTTP request stubbed, verify that the selected model and conversation are sent to the backend and the returned response is displayed. Verify missing configuration and provider failures do not produce an answer-shaped success.

**Acceptance scenarios:**

1. **Given** the selected provider has a configured key, **When** the owner submits a message, **Then** the backend uses that provider's configured model and the chat displays only the returned response.
2. **Given** a provider key is missing or the provider fails, **When** the owner submits a message, **Then** the UI explains the failure and does not fabricate an assistant response.
3. **Given** a chat conversation is active, **When** the page is closed or reloaded, **Then** the chat history is not restored or persisted by NIT AI; the UI discloses that messages are sent to the external provider.

## 6. Functional requirements

- **REQ-001:** The system MUST show incoming message content, current review status, and any saved draft.
- **REQ-002:** The system MUST keep a newly generated draft in pending-review status until an authorized owner decision is made.
- **REQ-003:** The system MUST let the owner approve or reject a pending message and MUST NOT send or call solely because a message was approved.
- **REQ-004:** The system MUST support draft generation through ChatGPT/OpenAI, Claude/Anthropic, Gemini, DeepSeek, Perplexity, and NVIDIA NIM.
- **REQ-005:** The system MUST report which supported AI providers have server-side credentials configured without exposing credential values.
- **REQ-006:** The system MUST return an actionable error when the selected provider is unconfigured, unreachable, returns an error, or returns no usable text.
- **REQ-007:** The system MUST accept a WhatsApp send only for an approved message with a non-empty draft, valid international-format recipient, and configured Meta WhatsApp credentials.
- **REQ-008:** The system MUST accept a voice call only for an approved message with a non-empty draft, valid international-format recipient, and configured Twilio Voice credentials.
- **REQ-009:** The system MUST use the approved draft as the WhatsApp message body and the spoken text for the Twilio call.
- **REQ-010:** The system MUST report a provider reference for a successful send/call and MUST NOT present failed upstream requests as successful actions.
- **REQ-011:** The system MUST read AI, channel, and database credentials from server-side environment configuration; it MUST NOT return them in API responses or embed them in frontend code.
- **REQ-012:** The system MUST provide an example environment file and setup instructions that distinguish placeholder configuration from actual secrets.
- **REQ-013:** The system MUST provide a configurable frontend API base address with a documented local default.
- **REQ-014:** The system MUST explain that a live external action needs valid provider accounts, credentials, and recipient consent.

## 7. Non-functional requirements

- **Privacy:** Message content sent for draft generation is processed by the selected external AI provider. The interface and documentation must make this provider choice apparent.
- **Security:** Secrets remain server-side and local populated environment files are excluded from version control.
- **Reliability:** Upstream errors, unavailable services, missing configuration, and invalid recipient input must be surfaced rather than converted to successful results.
- **Usability:** A first-time developer should be able to identify required tools, configure the environment, start both applications, and locate the health endpoint using the README.
- **Safety:** A generated draft is never an implicit authorization to send a message or place a call.

## 8. Key entities

- **Message:** Incoming text, sender/channel context, optional draft, and review status.
- **AI provider configuration:** Provider identifier, model selection, and server-only credential/configuration state.
- **Channel configuration:** Meta WhatsApp or Twilio Voice settings and a non-secret configured/not-configured status.
- **Recipient number:** A per-action international-format phone number supplied by the owner; it is not persisted as part of this milestone.
- **External action result:** Provider identifier and returned message/call reference for an explicitly initiated action.

## 9. Success criteria

- **SC-001:** In a configured local environment, a developer can follow the README and reach the frontend and backend health endpoint in 10 minutes or less, excluding dependency downloads and external account provisioning.
- **SC-002:** In testing, 100% of send/call attempts without an approved message, draft, valid number, or required channel configuration are rejected before being reported successful.
- **SC-003:** For every supported AI provider, the user can distinguish configured from unconfigured status without any secret value being shown.
- **SC-004:** A user can generate, review, and approve/reject a reply without triggering any external send or call.
- **SC-005:** Every successful external send/call returns an identifiable provider reference; every simulated upstream failure is visibly reported as a failure.

## 10. Assumptions and constraints

- The local profile supports database-backed accounts only while bound to loopback and issues in-memory bearer sessions; accounts share the local workspace and do not provide role management or multi-tenant separation. Protected profiles enforce the single-owner Auth0 model in [ADR-001](./docs/decisions/ADR-001-owner-authentication.md).
- The owner supplies provider accounts and secrets; this repository does not include API credentials.
- Local `.env` files are plaintext development convenience only; deployed environments must use an approved secret manager or protected deployment secret store.
- The launcher provisions a local file-backed H2 database automatically. MySQL use requires a pre-provisioned database and separate runtime/migration identities.
- The recipient number is entered for each external action and is not stored by this feature.
- The owner must comply with provider rules, recipient consent requirements, and channel messaging policies.
- No project constitution or prior clarification artifact was present during this specification pass.

## 11. Out of scope

- Automatic/background sending or calling.
- Gmail, LinkedIn, WhatsApp inbound webhook ingestion, and phone call transcription.
- Shared workspaces, multi-tenant/role management, production secret management, billing, and account provisioning.
- Production-grade migration rollout and backup/restore (local Flyway migrations and a manual bootstrap schema are provided; production validation remains a release gate).

## 12. Current implementation and release profile

This PRD separates the implemented local alpha from the production-capable target. A working local demo is not a production-readiness claim.

| Area | Current local alpha | Production target / gap |
|---|---|---|
| Web client | React/Vite dashboard; browser tests stub the API | Supported browser matrix and accessibility review |
| API | Java 25, Spring Boot 4.2.1, REST under `/api/v1`; local profile uses loopback-only developer bearer sessions; protected profiles enforce Auth0 JWT owner/scopes; NVIDIA/provider chat and draft generation use server-side keys; validated server-owned message creation, review transitions, and RFC 9457 error responses; selected actions are visible in an activity report | Production tenant/owner provisioning and validation, version policy, and deployment verification |
| Persistence | Local profile uses file-backed H2 with Flyway; MySQL remains configurable and uses versioned migrations; selected actions persist metadata-only activity events | Live MySQL staging validation, production migration rollout, backup/restore drills, retention policy |
| AI | One selected provider per draft request; credentials remain backend-side | Provider-specific timeout/retry policy, cost limits, data-processing review |
| Outbound channels | Explicit UI action after approval; Meta WhatsApp and Twilio Voice; owner-scoped idempotency and durable dispatch state; manual reconciliation for ambiguous outcomes | Provider webhooks/delivery receipts and operational alerts |
| Deployment | Local development only | TLS, managed secrets, hardened network policy, CI/CD, SLOs, rollback plan |

The local profile requires its loopback-only developer login and uses in-memory sessions that expire after eight hours. Its documented default account is for local testing only and MUST NOT be reused or exposed remotely. Protected profiles validate Auth0 JWTs and route scopes, but a production tenant and owner account have not been provisioned or live-verified. Message creation uses validated request/response models and server-owned fields; review transitions are enforced locally and sending requires the current approved state and a draft. The activity report contains selected event metadata only, is limited to the latest 100 entries, and has no retention policy. The application MUST remain local/trusted-user software until production identity configuration and the remaining release gates below are met.

## 13. End-to-end product workflow

1. The owner adds or loads a message. The application persists the sender, channel, message text, optional draft, status, and creation time.
2. The owner selects a configured AI provider. The backend sends the message text to that provider and persists the returned draft as `PENDING`.
3. The owner reviews the source message and draft, then chooses Approve or Reject. Generation and approval do not send a message or place a call.
4. For an approved message only, the owner enters a recipient in international phone-number format and explicitly chooses WhatsApp send or voice call.
5. The backend validates approval, draft, recipient, and channel configuration before calling the external provider. It returns the provider reference on success; it must surface failures without manufacturing a success result.

The automated Playwright suite verifies frontend workflows with mocked API responses. Backend integration tests use H2 and mocked external services. A manual staging smoke test is needed to verify real provider accounts; it must use a consenting test recipient and must never be part of routine automated tests.

## 14. Additional functional requirements

- **REQ-015 (Implemented locally):** The API MUST create new messages in `PENDING` state and MUST reject client-supplied identifiers, drafts, timestamps, or approval states.
- **REQ-016 (Implemented locally):** Protected profiles MUST authenticate the configured owner and enforce route scopes; the local profile MUST require a loopback-only local session for protected API routes. The API MUST enforce valid state transitions; rejected messages MUST NOT be re-approved through an unguarded update.
- **REQ-017 (Implemented locally):** Every external send/call request MUST carry an owner-scoped idempotency key or equivalent duplicate-prevention mechanism. Its durable lifecycle MUST distinguish success, explicit failure, and unknown outcomes without storing credentials, recipient numbers, or message content. Ambiguous outcomes MUST require reconciliation before a new attempt.
- **REQ-018 (Implemented locally):** The backend MUST validate non-blank sender/channel/message text, enforce 100/50/10,000-character field limits, and reject malformed or unknown fields before persistence or provider submission.
- **REQ-019 (Implemented locally):** All API errors MUST use a documented, stable response shape with a correlation identifier; errors MUST NOT include credentials, provider response bodies, or message content.
- **REQ-020 (Implemented locally):** Routine automated tests MUST use isolated test data and stub external AI/channel calls; they MUST NOT require live provider credentials or create real sends/calls.
- **REQ-021 (Planned):** The service MUST expose separate liveness and dependency-readiness signals so orchestration can distinguish process health from database availability.
- **REQ-022 (Planned):** The product MUST define data retention, deletion, backup, and restoration behavior for persisted messages and drafts before production use.
- **REQ-023 (Implemented locally):** The dashboard MUST show a persisted, newest-first report of the latest 100 selected workspace actions without exposing message content, recipient numbers, or credentials.
- **REQ-024 (Implemented locally):** The frontend MUST provide navigable overview, approval inbox, AI provider, connected channel, unresolved outbound-action, and activity-report pages with relevant filters. Reconciliation MUST require explicit operator confirmation that the external provider outcome was checked. See Story 6.
- **REQ-025 (Implemented locally):** Protected browser deployments MUST offer branded Auth0-hosted sign-in through Google, Microsoft, LinkedIn, GitHub, Facebook, and email, plus Auth0-managed signup and a read-only account profile. Only connections enabled in Auth0 are available, and the backend's configured single-owner authorization MUST remain enforced; signup MUST NOT grant workspace access. The local loopback profile MUST provide database-backed username/password signup and login, storing a one-way password hash, with session restoration and revocable logout. Optional bootstrap account values MUST come only from protected local environment configuration and MUST be hashed into the database; no application default credentials may be embedded in source or frontend. The local account routes MUST remain disabled in protected profiles. The frontend MUST NOT store hosted identity-provider passwords or client secrets. See Story 7.
- **REQ-026 (Implemented locally):** The AI providers page MUST display the configured provider/model and allow an authenticated owner to chat with the selected provider. Chat prompts MUST use server-side provider credentials, obey a provider-specific authorization scope, and display only actual provider responses; missing keys, invalid requests, and upstream failures MUST NOT be reported as successful replies. Chat history MUST remain transient in the browser and MUST NOT be persisted by the API. See Story 8.

## 15. Operational quality targets

These are target acceptance criteria for a supported release. They are not measured service-level objectives for the current local alpha.

- **OQ-001:** A new developer with the documented prerequisites can run `npm run dev`, create a sample message, and complete the local review flow within 20 minutes, excluding downloads and provider-account setup.
- **OQ-002:** The API rejects 100% of automated send/call attempts for pending or rejected messages, missing drafts, invalid phone numbers, or missing channel configuration before reporting success.
- **OQ-003:** Automated tests complete without external credentials, real AI calls, or real message/call delivery.
- **OQ-004:** A live staged send/call produces a provider reference and a corresponding operator-visible result; an ambiguous timeout is never retried blindly.
- **OQ-005:** No secret value appears in source control, client bundles, API responses, test reports, or routine application logs.
- **OQ-006:** A production release has a documented database backup and restore test, an incident contact, a rollback procedure, and a monitored readiness signal.

## 16. Privacy, safety, and production release gates

Message text and generated drafts are stored in the configured database. When the owner selects an AI provider, message text is sent to that provider under the provider account and its applicable terms. The product must disclose this behavior before first use and must not send unrelated conversation history. The recipient number is supplied per outbound action and is not persisted by the current flow.

The local alpha is not approved for public-network or multi-user deployment. Before any production release, all of the following are release blockers:

- Authentication and server-enforced authorization for every message and channel endpoint.
- Server-owned message status transitions and strict request DTO validation.
- Versioned schema migrations and tested backup/restore.
- Per-provider/channel timeouts, bounded retries, duplicate prevention, rate limits, and safe handling of ambiguous outcomes.
- TLS, managed secret injection, secret rotation procedures, and a CORS allowlist appropriate to the deployment.
- Redacted structured logs and correlation IDs are implemented locally; production still requires actionable alerts and an on-call/incident procedure.
- Documented retention/deletion, AI-provider data handling, user notice, and recipient-consent policy.
- Accessibility, dependency/security checks, reproducible builds, and a deployment rollback test.

## 17. Verification and traceability

| Verification layer | What it covers | What it does not prove |
|---|---|---|
| Java tests (`mvn -f .\backend\pom.xml verify`) | Backend logic and persistence behavior using H2/mocks | MySQL provisioning or live provider delivery |
| Browser tests (`npm test --prefix .\frontend`) | UI rendering, draft/review sequence, and approval-first UI behavior | Real REST/database/provider integration |
| Frontend build (`npm run build --prefix .\frontend`) | Production asset compilation | Runtime availability or accessibility compliance |
| Local manual smoke | Database-backed API and UI flow | Production availability or delivery guarantees |
| Staging provider smoke | Real account configuration and provider response | Guaranteed delivery or recipient receipt |

Requirement IDs REQ-001 through REQ-023 are the traceability keys. See [the requirements checklist](./requirements-checklist.md), [test guide](./docs/testing.md), [API guide](./docs/api.md), and [operations runbook](./docs/operations.md) for execution references.

## 18. Supporting-document map

- [Documentation index](./docs/README.md): canonical map and document boundaries.
- [Owner authentication decision](./docs/decisions/ADR-001-owner-authentication.md): production single-owner identity architecture.
- [Implementation backlog](./TODO.md): prioritized tasks traced to REQ-001 through REQ-023.
- [Architecture](./docs/architecture.md): components, trust boundaries, and data flows.
- [API contract](./docs/api.md): current REST routes, payloads, and known contract gaps.
- [Environment](./docs/environment.md): variable catalog and safe local configuration.
- [Security](./docs/security.md): threat boundaries, controls, and known blockers.
- [Testing](./docs/testing.md): repeatable automated and manual verification.
- [Operations](./docs/operations.md): local setup, smoke testing, and troubleshooting.
- [Deployment readiness](./docs/deployment.md): explicit production gate and release checklist.
