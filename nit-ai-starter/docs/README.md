# NIT AI documentation

This directory contains the supporting product and engineering guides for the current local-development alpha. The [PRD](../PRD.md) is the product-scope authority; the code and tests are the authority for current behavior.

| Guide | Purpose |
|---|---|
| [Architecture](./architecture.md) | Runtime components, boundaries, and data flows |
| [API](./api.md) | Current REST routes, payloads, and contract gaps |
| [Environment](./environment.md) | Configuration variables and safe secret handling |
| [Operations](./operations.md) | Local bootstrap, Flyway migrations, end-to-end smoke test, shutdown, and troubleshooting |
| [Security](./security.md) | Data handling, trust boundaries, controls, and known risks |
| [Privacy & retention](./privacy-and-retention.md) | Data classification, external provider notice, retention, and deletion |
| [Testing](./testing.md) | Automated coverage, repeatable commands, and live-test boundaries |
| [Deployment readiness](./deployment.md) | Why this alpha is not production-ready and the release gates |
| [ADR-001: Owner authentication](./decisions/ADR-001-owner-authentication.md) | Accepted production identity and single-owner access decision |

## Project entry points

- [README](../README.md): quick start and supported local workflow.
- [PRD](../PRD.md): requirements, scope, release profile, and success criteria.
- [TODO backlog](../TODO.md): prioritized execution tasks traced to PRD requirement IDs.
- [Requirements checklist](../requirements-checklist.md): review and release checklist.
- [Database guide](../database/README.md): MySQL setup and bootstrap schema.
- [Changelog](../CHANGELOG.md): notable changes.

## Documentation rules

- Do not describe a planned capability as implemented.
- Never place real credentials, provider response payloads, or personal message content in documentation, source control, screenshots, or test fixtures.
- Update the API guide when a route or request/response shape changes; update the PRD and checklist when product behavior or a requirement changes.
- Keep deployment guidance honest: local access is unauthenticated but loopback-only; protected profiles require configured Auth0 owner authentication and route scopes. Production identity provisioning and live login remain unverified.
- The root `npm run dev` command starts both local applications; local persistence uses a real, file-backed H2 database and remains separate from unverified live MySQL validation.
