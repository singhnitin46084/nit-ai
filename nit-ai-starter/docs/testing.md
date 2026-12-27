# Testing and verification

Tests are designed to be repeatable without real AI credentials or external message/call delivery.

## Prerequisites

- JDK 25 and Maven 3.6.3 or later.
- Node.js 22.12 or later and npm.
- Frontend dependencies installed from the lockfile.

## Commands

Run from the `nit-ai-starter` project root:

```powershell
mvn -f .\backend\pom.xml verify
npm ci --prefix .\frontend
npm test --prefix .\frontend
npm run build --prefix .\frontend
```

`mvn verify` compiles the Java application, runs Java tests, and packages the backend. Java integration tests use isolated H2 databases in MySQL compatibility mode; migration tests cover fresh schemas and legacy-schema adoption/upgrading while preserving a sample row. Local-auth tests cover account registration, BCrypt password storage, duplicate/invalid credentials, login, session validation, protected API access, and logout revocation. AI and channel providers are mocked, including the NVIDIA chat request/response shape. Playwright starts Vite and intercepts backend API requests; local-auth browser tests cover account creation, invalid login, session restoration, logout/re-login, and all five visible social options; AI chat tests cover model display, successful replies, missing configuration, and provider errors. The Auth0-specific configuration supplies fake public identifiers and intercepts hosted authorization endpoints to test social/email login and signup redirects. These browser tests validate UI and mocked auth/API behavior, not the live Java/MySQL/Auth0/provider stack. H2 migration coverage does not replace the MySQL smoke test. The production frontend build is a separate assertion.

## Coverage boundaries

| Layer | Verifies | Does not verify |
|---|---|---|
| Java unit/integration | Provider configuration safety, mocked NVIDIA chat request/response, draft persistence, approval checks, controller behavior, Flyway upgrade behavior and database-backed local auth in H2 MySQL mode | Live MySQL authentication/provisioning, live provider delivery |
| Playwright | Workspace pages and filters, responsive navigation, AI chat UI success/error handling, draft generation/review, approval and rejection safety, valid outbound recipients, unresolved-action reconciliation confirmation, local database-account signup/login/logout/session restoration, five social-auth redirects and hosted signup intent | Backend process, database, live Auth0 tenant, external APIs |
| Frontend build | Bundled production assets compile | Accessibility, deployment, runtime behavior |
| Manual local smoke | Real local database + API + browser wiring | Production availability or real external delivery |
| Manual provider smoke | Configured provider account and provider reference | Guaranteed recipient receipt or exactly-once delivery |

## Safe test policy

- Automated tests MUST NOT make real AI requests or send real WhatsApp messages or calls.
- Use fake values in test properties and fixtures.
- A live provider test is an operator action: use a dedicated account, test environment where available, a consenting recipient, a low-risk message, and explicit approval.
- Do not retry a send/call automatically after a timeout with unknown outcome; first reconcile through the provider's console/API.

See [operations](./operations.md) for the local full-stack smoke flow and [the PRD](../PRD.md) for release criteria.

## Supported desktop and mobile browsers

- **Desktop**: Chrome 120+, Microsoft Edge 120+, Firefox 121+, Safari 17+
- **Mobile**: iOS Safari 17+, Android Chrome 120+
- **Viewport coverage**: Automated Playwright E2E tests verify Desktop (`1280x800`), Tablet (`768x1024`), and Mobile (`390x844`) layouts, zero horizontal overflow, and `>= 44px` mobile touch targets.
