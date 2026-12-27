# REST API

**Base URL:** `http://127.0.0.1:5000/api/v1`  
**Versioning:** path prefix `v1`  
**Authentication:** local profile requires a short-lived local developer bearer token and is loopback-only; protected profiles require an Auth0 bearer token  
**CORS:** explicit origins from `APP_CORS_ALLOWED_ORIGINS`; local profile permits the Vite localhost origins

All routes below are relative to the base URL. JSON property names use camelCase. Every response includes a server-generated `X-Correlation-ID` header. Errors use the stable `application/problem+json` contract below.

Protected-profile requests require a JWT with the configured issuer, API audience, exact owner `sub`, and the route scope listed below. Invalid/missing tokens receive `401`; valid owner tokens without the required scope receive `403`. In the local profile, signup/login issues a random in-memory bearer token with an eight-hour lifetime; all API routes except health and local signup/login require it. `GET /health` is intentionally public and contains no dependency or configuration details.

| Route group | Required scope |
|---|---|
| `GET /messages`, `GET /messages/{id}` | `messages:read` |
| `POST /messages` | `messages:write` |
| `POST /messages/{id}/draft` | `messages:draft` |
| `POST /ai/chat` | `providers:chat` |
| `PATCH /messages/{id}/status` | `messages:review` |
| `DELETE /messages/{id}` | `messages:delete` |
| `GET /ai/providers` | `providers:read` |
| `GET /channels/status` | `channels:read` |
| `POST /messages/{id}/whatsapp`, `POST /messages/{id}/call` | `channels:send` |
| `GET /outbound-actions/{id}`, `PATCH /outbound-actions/{id}/reconciliation` | `channels:send` |
| `GET /activity` | `activity:read` |

## Routes

| Method and path | Request | Success | Purpose |
|---|---|---|---|
| `GET /health` | — | `200` JSON | Process liveness only; does not test MySQL |
| `POST /auth/local/register` | `{"username":"…","displayName":"…","password":"…"}` | `201` bearer-token response; `400` invalid input; `409` duplicate username | Local-profile only; create a database account; passwords require at least 12 characters and are stored as BCrypt hashes |
| `POST /auth/local/login` | `{"username":"…","password":"…"}` | `200` bearer-token response; `401` for invalid credentials | Local-profile only; authenticate against the local accounts table |
| `GET /auth/local/session` | Bearer token | `200` username, display name, and remaining lifetime | Validate a local session |
| `POST /auth/local/logout` | Bearer token | `204` | Revoke the local session |
| `GET /messages` | — | `200` array of messages | List all messages; there is no pagination yet |
| `POST /messages` | `sender`, `channel`, `messageText` | `201` message JSON | Create a pending message; server supplies ID, status, and timestamp |
| `GET /messages/{id}` | — | `200` message; `404` if absent | Read a message |
| `DELETE /messages/{id}` | — | `204`; `404` if absent | Delete a message |
| `PATCH /messages/{id}/status?value=APPROVED` | Query parameter `value` (`APPROVED`, `REJECTED`, or `PENDING`) | `200` message; `400` for unsupported value; `409` for a disallowed transition | Approve, reject, or revoke an approval |
| `POST /messages/{id}/draft?provider=nvidia` | Optional `provider`; default is `gemini` | `200` message | Generate and persist a draft |
| `GET /ai/providers` | — | `200` provider-status array | List supported providers, model names, and configured booleans; never returns keys |
| `POST /ai/chat` | `provider` and alternating `messages` ending with a user message | `200` provider reply; problem response on failure | Send an ephemeral chat conversation to the selected configured AI provider |
| `GET /channels/status` | — | `200` configured booleans | Report whether WhatsApp and Voice credentials are present |
| `POST /messages/{id}/whatsapp` | `{"phoneNumber":"+14155552671"}` and `Idempotency-Key` header | `200` completed action; `202` dispatching/unknown; problem response on failure | Send an approved draft through Meta |
| `POST /messages/{id}/call` | `{"phoneNumber":"+14155552671"}` and `Idempotency-Key` header | `200` completed action; `202` dispatching/unknown; problem response on failure | Place a Twilio call that reads the approved draft |
| `GET /outbound-actions/{id}` | — | `200` owner-scoped action; `404` if absent or not owned | Inspect a persisted dispatch and reconciliation state |
| `GET /outbound-actions/unresolved` | — | `200` latest 100 owner-scoped dispatching/unknown actions | Recover actions after a browser tab or backend process closes |
| `PATCH /outbound-actions/{id}/reconciliation` | `{"outcome":"SUCCEEDED","providerReference":"optional provider reference"}` | `200` reconciled action; `409` if not eligible | Record the result confirmed in the provider console |
| `GET /activity` | — | `200` array of activity events | List the latest 100 recorded workspace actions |

Local authentication routes are registered only when the backend runs with the loopback-only `local` Spring profile. A `RESOURCE_NOT_FOUND` response from these routes usually means the backend was started without that profile; use the project launcher (`npm run dev`).

### Message representation

Create request:

```json
{
  "sender": "Demo contact",
  "channel": "WhatsApp",
  "messageText": "Can we move our meeting?"
}
```

Response representation:

```json
{
  "id": 101,
  "sender": "Demo contact",
  "channel": "WhatsApp",
  "messageText": "Can we move our meeting?",
  "draft": "Thanks for asking. I can check and confirm.",
  "status": "PENDING",
  "createdAt": "2026-12-27T12:00:00"
}
```

Create requests accept only `sender`, `channel`, and `messageText`. They must be non-blank and are limited to 100, 50, and 10,000 characters respectively. Unknown properties (including `id`, `draft`, `status`, and `createdAt`), malformed JSON, and invalid fields return `400` without creating a record. The server initializes status to `PENDING` and assigns the ID and timestamp.

The `createdAt` timestamp is local date-time data without an explicit offset. The API does not currently promise ordering or pagination for message lists.

### Activity report

`GET /activity` returns the latest 100 persisted events, newest first. Each event contains its ID, optional message ID, event type, success/failure outcome, correlation ID, and timestamp. Events cover message creation/deletion, draft generation, review decisions, and WhatsApp/voice outcomes. They intentionally omit message bodies, drafts, recipient numbers, credentials, and provider response bodies. This is an operational activity view, not an immutable or complete delivery audit; retention is not yet defined.

### Outbound action idempotency and reconciliation

Every send/call requires an `Idempotency-Key` header containing 16–128 ASCII letters, digits, `.`, `_`, `:`, or `-`. The browser generates a UUID and retains it in the current tab until the action is known to have succeeded or failed. Clients must reuse the same key for retries of the same action and must not reuse it for a different message, channel, or recipient. Keys are unique per owner and channel. Reusing a key for another message in the same channel returns `409` and never dispatches; another channel is a separate idempotency scope.

The API verifies approval and draft under a message row lock, then commits an outbound-action reservation before making the provider request. The durable record stores the message ID, channel, requesting owner, idempotency key, state, timestamps, a redacted provider-reference suffix, and a safe failure code; it never stores recipient numbers, message/draft text, credentials, or provider response bodies. States are:

- `DISPATCHING`: a reservation exists and the provider request may be in progress. Replays return `202` and do not dispatch again.
- `SUCCEEDED`: provider returned a usable reference. Replays return the same successful action with a redacted reference; they do not dispatch again.
- `FAILED`: the request was explicitly rejected or prevented before dispatch. The same key will not be dispatched again.
- `UNKNOWN`: a timeout, provider 5xx, unusable success response, or unexpected provider failure means the provider may have acted. The response is `503` with `actionId` and `actionState`; never retry with a new key until reconciliation.

Use `GET /outbound-actions/{id}` to inspect an action, or `GET /outbound-actions/unresolved` to recover up to 100 unresolved actions for the authenticated owner. If its outcome is `UNKNOWN` (or it remains `DISPATCHING` for at least two minutes after an interrupted backend process), verify the action in the provider console before calling the reconciliation endpoint. Set `outcome` to `SUCCEEDED` or `FAILED`; include a provider reference only if known. The API stores only its redacted suffix. Reconciliation records an operator decision and does not contact the provider or retry the action. `DISPATCHING` requests have a 30-second read timeout and five-second connect timeout. The two-minute threshold prevents reconciling a live request.

Example successful action:

```json
{
  "actionId": 84,
  "messageId": 101,
  "channel": "WHATSAPP",
  "state": "SUCCEEDED",
  "providerReference": "***abc123",
  "failureCode": null,
  "createdAt": "2026-12-27T12:00:00",
  "updatedAt": "2026-12-27T12:00:02",
  "reconciledAt": null
}
```

Example:

```json
{
  "id": 42,
  "messageId": 101,
  "eventType": "MESSAGE_APPROVED",
  "outcome": "SUCCESS",
  "correlationId": "39e8f63a-4a33-4e77-9bf5-81a7398138e2",
  "createdAt": "2026-12-27T12:00:00"
}
```

### Provider and channel status examples

```json
{"id":"nvidia","name":"NVIDIA","configured":false,"model":"meta/llama-3.3-70b-instruct"}
```

```json
{"whatsappConfigured":false,"voiceConfigured":false}
```

`configured` indicates that required environment values are non-empty. It does not verify credentials, permissions, account health, model availability, or recipient eligibility.

### AI chat

`POST /ai/chat` accepts only `openai`, `anthropic`, `gemini`, `deepseek`, `perplexity`, or `nvidia`. The `messages` array must alternate user and assistant turns, start and end with a user message, contain no more than 19 entries, and limit each message to 10,000 characters. The backend uses the selected provider's configured model and returns `{ "provider": "nvidia", "reply": "..." }`. Conversations are held only in the browser page and are not persisted by the API. User prompts are sent to the selected external provider and are subject to that provider's terms and data-retention practices. A missing key, provider failure, or empty response returns an error; no assistant reply is fabricated.

## Validation and upstream failures

- Phone numbers must match `+` followed by 8–15 digits, with a non-zero first digit after `+`.
- Sending or calling a message that is not currently `APPROVED`, or has no draft, returns `409 Conflict`.
- Missing provider/channel configuration returns `503 Service Unavailable`.
- Unknown AI provider and malformed phone number return `400 Bad Request`.
- An upstream provider HTTP error is mapped to `502 Bad Gateway`; an unreachable upstream is mapped to `503`.
- Provider responses with missing message/call references are treated as failures.

Consumers must use the HTTP status as the primary success signal. Do not retry a non-idempotent outbound request after an ambiguous timeout.

## Error contract

Errors use RFC 9457 Problem Details with `type`, `title`, `status`, `detail`, `instance`, `code`, and `correlationId`. The `correlationId` matches the `X-Correlation-ID` response header and the structured request log. Validation failures may include `invalidParams`, an array of `{ "name", "reason" }` pairs; rejected values are never included. Authentication and authorization errors do not disclose token or policy details. Unexpected errors return a generic message; use the correlation ID to find the server log.

```json
{
  "type": "about:blank",
  "title": "Conflict",
  "status": 409,
  "detail": "The request conflicts with the current resource state.",
  "instance": "/api/v1/messages/101/status",
  "code": "STATE_CONFLICT",
  "correlationId": "39e8f63a-4a33-4e77-9bf5-81a7398138e2"
}
```

| Status | Error code | Meaning |
|---|---|---|
| `400` | `VALIDATION_ERROR` or `INVALID_REQUEST` | Invalid fields, malformed JSON, or missing required input |
| `401` | `AUTHENTICATION_REQUIRED` or `INVALID_CREDENTIALS` | Missing/invalid bearer token or rejected local account credentials |
| `403` | `ACCESS_DENIED` | Authenticated token lacks owner or route permission |
| `404` | `RESOURCE_NOT_FOUND` | Requested message or resource does not exist |
| `405` | `METHOD_NOT_ALLOWED` | HTTP method is not supported for the route |
| `409` | `STATE_CONFLICT` or `OUTBOUND_ACTION_FAILED` | Review transition/precondition conflict or replay of an explicitly failed action |
| `502` | `UPSTREAM_FAILURE` | An external provider rejected or returned an unusable response |
| `503` | `SERVICE_UNAVAILABLE` | A required provider or channel is unavailable or not configured |
| `500` | `INTERNAL_ERROR` | Unexpected server error; response omits exception and data details |

Outbound dispatch failures use `OUTBOUND_ACTION_FAILED` or `OUTBOUND_ACTION_UNKNOWN` and include the durable `actionId` and `actionState` properties. A replay of an unknown or dispatching key returns `202`; a replay of an explicitly failed key returns `409`.

## Local-only contract limitations

Review transitions are server-enforced: `PENDING` may become `APPROVED` only when a draft exists, or `REJECTED`; `APPROVED` may return to `PENDING` to revoke approval or regenerate a draft; `REJECTED` is terminal. Regenerating an approved message first revokes approval, so a failed provider call cannot leave the prior draft approved. Sending/calling requires the current server-side `APPROVED` state and a non-empty draft, checked under a row lock when the durable dispatch intent is committed.

The local profile accepts the developer login only while bound to loopback. Its opaque bearer sessions are kept in memory and expire after eight hours; logout revokes the token. All message, provider, channel, and activity routes require a valid local session. Non-local profiles do not create or accept local developer sessions and fail startup until issuer, audience, owner-subject settings, and the required route scopes are supplied.

Live MySQL, Auth0, and provider-account verification remain separate environment-gated tasks. Message-list pagination and an activity retention policy also remain open.
