# Architecture

**Status:** Current local-development alpha

## Components

```mermaid
flowchart LR
    Owner[Workspace owner] -->|127.0.0.1:3000| UI[React + Vite dashboard]
    UI -->|REST /api/v1| API[Spring Boot API<br/>Java 25]
    API --> DB[(H2 locally / MySQL<br/>messages + activity_events + outbound_actions)]
    API -->|selected draft request| AI[One configured AI provider]
    API -->|explicit approved action| WA[Meta WhatsApp Cloud API]
    API -->|explicit approved action| TW[Twilio Voice API]
```

The browser never receives provider credentials. The Java API reads provider and channel credentials from its process environment. The frontend's `VITE_API_BASE_URL` selects the API address; local CORS allows only the configured localhost/loopback origins, while protected deployments must set exact origins.

## Request flows

### Draft and approval

1. The workspace loads messages, provider and channel configuration status, the latest 100 activity events, and unresolved outbound actions for its operational pages.
2. The owner selects a provider and requests a draft for a message.
3. The backend reads the message from MySQL, sends its text to the selected provider, and stores the returned draft with `PENDING` status.
4. The owner separately approves or rejects the message. Approval requires a non-empty draft; approval can be revoked back to pending review, and rejection is terminal. Approval does not call an external channel.

### Outbound action

1. The owner enters a recipient and selects WhatsApp or voice call for an approved message; the browser sends a stable `Idempotency-Key`.
2. The API validates the key and recipient, verifies approval and draft under a row lock, then commits an owner-scoped dispatch reservation.
3. Only the request that created the reservation calls the provider. Duplicate requests return its persisted state without dispatching again.
4. Explicit failures are recorded as `FAILED`; timeouts, provider 5xx responses, and unusable success responses become `UNKNOWN`. An operator verifies the provider console and records reconciliation; this never retries the action.

There is no inbound email/WhatsApp ingestion, webhook receiver, background worker, message queue, or automated send path in this milestone.

## Data model

The `messages` table stores `sender`, `channel`, `message_text`, optional `draft`, `status`, and `created_at`. Drafts are persisted as plaintext in the configured database. The `activity_events` table stores selected action metadata, outcome, timestamp, optional message ID, and request correlation ID; it does not store message content or recipient details. The `outbound_actions` table stores message ID, channel, owner, idempotency key, lifecycle state, timestamps, safe failure code, and a redacted provider-reference suffix. It omits recipient numbers, content, credentials, and provider response bodies. Activity-event retention is not yet defined.

Flyway applies versioned migrations from `backend/src/main/resources/db/migration` before Hibernate validates the entity mapping. A non-empty legacy database without migration history is adopted at baseline version 1 only when its `messages` table matches the original schema. If the complete current [database bootstrap](../database/schema.sql) is applied manually, set `DB_BASELINE_VERSION=5` to prevent Flyway from replaying table-creation migrations. Migration V4 adds durable outbound action state, and V5 adds loopback local accounts with password hashes; see the [database guide](../database/README.md) for backup and adoption requirements.

## Runtime boundaries

- **Frontend:** React/Vite; local dev server on port 3000.
- **Backend:** Java 25 and Spring Boot 4.2.1; local API on port 5000.
- **Database:** MySQL; create the database before starting the backend. Flyway creates or upgrades the table, and Hibernate validates the final schema.
- **Tests:** Java tests use H2 in MySQL compatibility mode and exercise Flyway migrations; browser tests intercept API requests and do not start the backend.
- **Health:** `/api/v1/health` reports that the process responds; it does not check MySQL or external provider reachability.

See [API](./api.md), [operations](./operations.md), and [deployment readiness](./deployment.md) for the contract and execution steps.
