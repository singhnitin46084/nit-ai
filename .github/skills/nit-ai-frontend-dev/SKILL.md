---
name: nit-ai-frontend-dev
description: >-
  Use this skill when modifying the React + Vite frontend in
  nit-ai-starter/frontend, including AuthContext, API client, workspace UI,
  or Playwright browser tests.
---

# NIT AI Frontend Development

Use this skill when working on `nit-ai-starter/frontend/`.

## Key Files & Conventions

- **Dev Server & Proxy (`vite.config.js`):** Runs on `http://127.0.0.1:3000` (host `0.0.0.0`) and proxies `/api/v1` to `http://127.0.0.1:5000`.
- **Authentication Boundary (`src/auth/AuthContext.jsx`):**
  - When `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID`, and `VITE_AUTH0_AUDIENCE` are unset on loopback (`localhost`, `127.0.0.1`, `::1`), `LocalDevelopmentSession` renders the local username/password sign-in and signup form (`.local-login-form`).
  - Keep HTML5 validation patterns valid in UnicodeSets `v`-mode (e.g. `pattern="[A-Za-z0-9._-]{3,64}"` with `-` at the end, never `.-_`).
  - When Auth0 `VITE_AUTH0_*` env vars are set, `Auth0Provider` handles OIDC PKCE and social connections (`Google`, `Microsoft`, `LinkedIn`, `GitHub`, `Facebook`).
- **API Client (`src/services/api.js`):**
  - Attaches `Authorization: Bearer <token>` via `setAccessTokenProvider`.
  - Parses RFC 9457 `ProblemDetail` (`detail`, `code`, `correlationId` / `X-Correlation-ID`) into user-facing errors without fabricating success states.
- **Playwright Tests:**
  - `tests/e2e/*.spec.js`: Uses `installApiMocks(page)` and `signInLocalAccount(page)` from `tests/e2e/fixtures.js` against port `3000`.
  - `tests/auth/social-login.spec.js`: Runs with `playwright.auth.config.js` on port `5174` with `VITE_AUTH0_*` env vars injected.

## Verification

```powershell
npm test --prefix nit-ai-starter/frontend
npm run build --prefix nit-ai-starter/frontend
```
