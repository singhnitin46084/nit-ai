---
name: nit-ai-secure-env
description: >-
  Use this skill when adding or changing environment variables, credentials,
  local .env paths, or startup configuration for NIT AI without exposing secrets.
---

# NIT AI Secure Environment Configuration

Use this skill when adding or changing environment variables, credentials, or startup configuration.

## Rules

- Never read, print, copy, or commit actual `.env` contents in tool output, logs, or source control.
- Keep local backend `.env` under `%LOCALAPPDATA%\NIT-AI\.env`, outside synced project directories. Use `NIT_AI_ENV_FILE` only when a different protected local path is needed.
- Commit placeholder-only `.env.example` files (`nit-ai-starter/.env.example`, `nit-ai-starter/frontend/.env.example`); keep `.env`, `.env.*`, API tokens, keys, and passwords ignored.
- Add every accepted backend variable to `$allowedVariables` (and secret names to `$secretVariables`) in [start-backend.ps1](../../nit-ai-starter/scripts/start-backend.ps1).
- Reject duplicate names and placeholder secret values; never echo values in logs or errors.
- Existing process-level environment variables take precedence over `.env` values.
- Frontend `VITE_*` values (`VITE_API_BASE_URL`, `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID`, `VITE_AUTH0_AUDIENCE`) are public build-time configuration and must never contain credentials.
- Use a deployment platform's secret manager for non-local environments; do not deploy `.env` files.
- Keep `.agents/hooks.json` (`env-secret-guard`) enabled to prevent accidental reading or printing of `.env` files.

## Validation

1. Verify `.env` paths are ignored by Git without reading their contents.
2. Verify `.env.example` remains visible and up to date with `application.properties` and `start-backend.ps1`.
3. Run backend tests and frontend build to confirm configuration changes do not break startup or tests.
