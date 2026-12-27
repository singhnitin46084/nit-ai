# Security and privacy

## Trust boundary

The supported local-development profile is available only while bound to `127.0.0.1`; its startup guard rejects other profiles and non-loopback bindings. Local sign-up and login use the `local_accounts` database table; passwords are stored as BCrypt hashes, never plaintext. Successful registration/login issues an opaque, random, eight-hour bearer token held in backend memory; all API routes except health and local signup/login require that token. Logout revokes the session; backend restart invalidates all local sessions while accounts remain in the database. Every non-local profile requires an Auth0-issued bearer token for protected API routes and does not enable local account registration. The public health endpoint exposes only process liveness. CORS is an origin policy, not authentication or authorization.

## Data flows

- Incoming message text and generated drafts are stored in the configured database (file-backed H2 locally, or MySQL when configured).
- A minimal `activity_events` record is stored for selected message, draft, review, and outbound actions. It contains event metadata and a correlation ID, not message content or recipient details.
- Every outbound request has a durable `outbound_actions` record with owner, message ID, channel, idempotency key, state, timestamps, safe failure code, and only a redacted provider-reference suffix.
- Draft generation sends the current message text to the selected external AI provider. Provider terms, retention, and processing location apply.
- AI chat sends the current in-memory conversation to the selected external AI provider. The API does not persist the chat history; provider terms and retention apply.
- An explicit WhatsApp or Voice action sends the approved draft and recipient to Meta or Twilio.
- Outbound-action records never persist recipient numbers, message/draft text, credentials, auth headers, or provider response bodies. Request logs do not include the idempotency header.
- Provider keys are backend configuration only. The status API returns configured booleans and model names, not secret values.

## Current controls

- Local secrets are kept in `%LOCALAPPDATA%\NIT-AI\.env` by default and ignored by Git.
- The PowerShell launcher allowlists variable names, rejects duplicate assignments and obvious placeholder secrets, and avoids printing values.
- Protected profiles validate JWT signature, exact issuer, audience, expiry, not-before, owner subject, and route scopes; unmatched API routes are denied.
- Protected-profile AI chat requires the dedicated `providers:chat` scope; provider keys remain server-side and the API does not persist chat turns.
- Production browser requests use OIDC Authorization Code + PKCE and short-lived bearer tokens. Auth0 settings are public identifiers; provider credentials remain backend-only.
- The hosted sign-in page requests Auth0-managed Google, Microsoft, LinkedIn, GitHub, Facebook, or email authentication. Auth0 owns hosted social-provider secrets and hosted account signup/password handling; those identities do not change the backend's exact single-owner subject allowlist. Account linking or broader hosted multi-user authorization requires explicit identity/data-isolation work.
- Local accounts are created by the local-only signup endpoint and stored in the configured database with a BCrypt password hash. Local login never uses a built-in/default account or password. Social login buttons remain visible in local mode but are disabled until Auth0's public SPA configuration is supplied; the loopback profile itself does not implement OAuth.
- Local accounts and their bearer sessions exist only under the guarded local profile; sessions expire after eight hours, are revoked at logout, and are lost at backend restart. The profile is rejected when combined with another active profile or a non-loopback address.
- The local SPA keeps its short-lived bearer token in tab-scoped `sessionStorage` to survive reloads; this storage is readable by same-origin scripts and is permitted only for the loopback development profile. Hosted Auth0 sessions continue to use the Auth0 SDK.
- CORS uses explicit configured origins, disallows wildcard origins, and does not enable cookies.
- API errors use safe RFC 9457 responses with stable codes and the matching correlation ID; unexpected exception details are not returned to clients.
- Unconfigured providers/channels fail rather than return fabricated success.
- The outbound controller checks `APPROVED` state and a non-empty draft; phone numbers are checked against an international-format pattern.
- Outbound approval is checked under a message row lock before a durable reservation is committed. A unique owner/channel/idempotency-key constraint blocks duplicate provider dispatches, and timeouts remain `UNKNOWN` rather than being retried.
- Reconciliation is owner-scoped and requires checking the provider console first; it records a confirmed outcome and never reissues the provider operation.
- Provider HTTP connect/read timeouts bound outbound requests.
- Structured request logs include method, path, status, duration, and a server-generated correlation ID; request bodies, query strings, and credentials are not logged. The activity report exposes selected event metadata only.
- Twilio speech text is escaped before it is inserted into TwiML.
- Automated tests use fake data, H2, and mocked external services.

These are prototype controls, not a security certification.

## Known risks and required fixes

1. **Identity provisioning:** The Auth0 tenant, owner account, API audience/scopes, allowed callback URLs, and production secrets have not been provisioned or live-verified. Non-local startup fails without issuer, audience, and owner subject configuration.
2. **Approval window:** Review transitions and dispatch reservations are individually row-locked. Once a valid dispatch intent is committed, the provider call can remain in progress while the owner revokes approval; the action is not cancellable after dispatch starts.
3. **Plaintext content:** Messages and drafts are stored in the configured database without an application-level retention or deletion schedule. Local account passwords are one-way hashed.
4. **External processing:** The product has no first-use disclosure or provider-specific consent setting yet.
5. **Delivery evidence:** Provider acceptance is not proof of final recipient delivery. Webhook-based provider reconciliation and delivery receipts remain future work; current reconciliation is manual.
6. **Operational protections:** Rate limiting, database readiness, metrics, and alerts are not implemented. The activity report is limited operational history, not an immutable or complete audit trail; its retention period is also undefined.
7. **Transport/deployment:** Production still needs TLS, protected secrets, restricted network access, and a reviewed deployment CORS policy.

Resolve these items before public, multi-user, or production deployment. See [deployment readiness](./deployment.md).

## Production owner-authentication decision

[ADR-001](./decisions/ADR-001-owner-authentication.md) selects Auth0 with OIDC Authorization Code + PKCE, short-lived API access tokens, exact issuer/audience validation, and an immutable owner-subject allowlist. Backend route authorization and browser token handling are implemented. Local database signup/login is a separate loopback-only development feature, not a production identity option; protected-profile use still requires provisioned Auth0 settings and an operationally verified owner account.

## Handling rules

- Never commit, print, or transmit secret values in source control, CI output, screenshots, support requests, or chat.
- Do not put secrets into `VITE_*` variables; those values are public in browser bundles.
- Use test recipients who have consented. A successful API response does not prove a recipient received or read the message.
- Do not log raw message content, drafts, access tokens, auth headers, or provider response bodies.
- If a credential may have been exposed, revoke and rotate it with the provider. Removing the local copy is not sufficient.
