# ADR-001: Single-owner authentication

- **Status:** Accepted and implemented for protected profiles; live Auth0 provisioning remains incomplete
- **Date:** 2026-12-27
- **Scope:** Production identity architecture; this decision does not change the local-alpha release profile

## Context

The initial API had no authentication. This decision records the production identity model now implemented for protected profiles. The separate local-development profile uses a loopback-only developer login and is not a deployable identity option. CORS is not an authorization boundary.

## Decision

Use **Auth0 as the managed OpenID Connect identity provider** for the single owner. Use OIDC Authorization Code Flow with PKCE in the browser and short-lived access tokens for the API. Do not implement password storage, token signing, or token validation from scratch.

The API validates each protected request using Spring Security's JWT resource-server support and the configured issuer's JWKS:

- Require the exact configured HTTPS issuer (`iss`) and API audience (`aud`).
- Validate the signature against the issuer's published signing keys, plus `exp` and `nbf`; allow only the library's explicitly configured signing algorithms.
- Require the exact configured owner `sub`. Do not authorize by email address, display name, or an unverified client-supplied identity.
- Require the API scope appropriate to the route. The policy applies to all `/api/v1/**` message, draft, provider-status, and channel-action endpoints; new API routes are denied by default until assigned a policy.
- Reject malformed, expired, wrong-issuer, wrong-audience, wrong-subject, or insufficient-scope tokens before database or provider work. Never fall back to unauthenticated access when metadata or key verification fails.

### Account lifecycle

Disable public self-registration. An operator provisions one owner account in the Auth0 tenant, enables and requires MFA, and records that account's immutable subject in protected deployment configuration. To replace the owner, provision and verify the replacement first, update the subject allowlist, then disable the old account and revoke its sessions. Do not place tenant secrets or owner identifiers in frontend assets.

### Issuer, audience, and signing-key rotation

Configure the exact tenant issuer and API audience independently per environment. Discover signing keys only from the configured issuer over TLS and use the JWT library's JWKS cache and refresh behavior. A key-fetch or validation failure must fail closed. Provider key rotation is handled through JWKS refresh; never pin a single signing key or accept an unverified token.

### Browser session and logout

Use the provider's maintained SPA SDK with Authorization Code + PKCE. Keep access tokens in memory, request no long-lived refresh token for the initial single-owner release, and use a short access-token lifetime (at most 10 minutes). Logout clears the local SDK cache and redirects through the provider logout endpoint to terminate the provider session. A previously issued self-contained access token may remain valid until expiry; the short lifetime bounds that window.

### Local development and tests

The local alpha permits account signup and login only while bound to loopback. Local identities and BCrypt password hashes live in the application database; opaque bearer sessions are in-memory and are not accepted by protected profiles. There is no default local account or credential. Local account registration is not a production identity option and must not be enabled by any deployable profile. Production startup must fail if required issuer, audience, or owner-subject configuration is missing.

Automated tests must not use live Auth0 credentials. Security tests should issue tokens with a test-only signing key and local test issuer/JWKS (or the security library's supported test decoder), covering valid owner access and invalid signature, issuer, audience, expiry, subject, and scope. Test signing keys and tokens must never be reused in deployments.

## Consequences

- The production API has one explicit trusted identity source and one owner; roles, self-service registration, and multi-tenancy remain out of scope.
- A production deployment requires an Auth0 tenant, an API audience, an MFA-protected owner account, and protected owner-subject configuration.
- Every API route needs a deliberate scope/policy mapping and negative authorization tests before the authentication gate can pass.
- The local profile is not intended for public exposure. Protected profiles enforce the documented owner and route-scope policy; production release still requires provisioned identity settings and operational verification.
