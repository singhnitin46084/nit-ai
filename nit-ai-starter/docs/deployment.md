# Deployment readiness

**Current disposition: Not production-ready.** Protected-profile Auth0 JWT authorization and versioned Flyway migrations are implemented, but production identity/database configuration and live verification are incomplete. There is no production deployment manifest or release pipeline.

## Production release gates

All gates below require an owner and evidence before a production approval:

- [ ] Provision and verify the Auth0 tenant, single owner, API audience/scopes, callback/logout URLs, production issuer/audience/owner settings, and exact CORS origins using [ADR-001](./decisions/ADR-001-owner-authentication.md).
- [x] Replace persistence-entity request binding with validated request/response DTOs; reject client-managed fields and enforce documented field limits.
- [x] Enforce legal review-state transitions locally; verify protected-profile identity and deployment configuration before release.
- [x] Use a stable RFC 9457 error contract and consistent missing-message handling locally; validate the contract in protected deployment environments.
- [ ] Validate Flyway upgrades from the supported existing schema against MySQL, with a verified backup and a separate migration identity.
- [ ] Document data classification, provider disclosure/consent, retention, deletion, and data-subject handling.
- [ ] Configure TLS, managed secrets, secret rotation, and network restrictions for the API/database.
- [ ] Restrict CORS to deployment origins, add rate limits, and enforce transport-level payload limits; API message fields have validation limits.
- [ ] Verify bounded connect/read timeouts and provider-specific retry behavior in staging; local connect/read timeouts and no-automatic-retry behavior are implemented.
- [ ] Exercise owner-scoped duplicate prevention and manual reconciliation against staging provider accounts; local durable action states are implemented.
- [ ] Validate access, retention, and operations for the local redacted outbound-action audit record; production audit retention remains undefined.
- [ ] Add liveness/readiness probes, structured redacted logs, metrics, actionable alerts, and an incident runbook.
- [ ] Define backup retention and successfully rehearse database restore.
- [ ] Run dependency/security checks, automated tests, accessibility review, and a deployment rollback exercise in CI.
- [ ] Review provider account permissions, sending policies, recipient consent, and applicable legal requirements.

## Deployment configuration principles

- Supply secrets through a managed platform secret store; never deploy a project `.env`.
- Use a dedicated database identity with least privilege and an explicitly managed TLS connection.
- Use an explicitly supported JDK/Maven/Node version and lockfile-driven frontend installation.
- Keep provider/model IDs configurable and validate their availability during controlled staging checks.
- Separate development, staging, and production credentials/accounts. Never use production recipients in automated tests.

Until the gates are complete, do not describe this starter as highly available, compliant, secure for multiple users, or capable of guaranteed delivery. See the [PRD release profile](../PRD.md#12-current-implementation-and-release-profile).
