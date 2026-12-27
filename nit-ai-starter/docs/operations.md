# Local operations runbook

This runbook brings up the local alpha on Windows. From the project root, `npm run dev` starts the backend and frontend together; the backend selects the `local` profile only when no profile has been explicitly set. It binds to loopback, stores local sign-up accounts in a persistent H2 file by default, and hashes passwords before saving them. This does not provision third-party accounts or send a message/call automatically.

## 1. Prerequisites

- JDK 25, Maven 3.6.3+, and Node.js 22.12+.
- MySQL Server and separate application/migration accounts only when choosing MySQL instead of the default local H2 database.
- The repository opened at the `nit-ai-starter` folder in PowerShell.

Confirm the toolchain:

```powershell
java -version
mvn -v
node -v
npm -v
```

Maven must report Java 25. If it does not, set `JAVA_HOME` to the JDK 25 installation and prepend its `bin` directory to the current terminal's `PATH`.

## 2. Configure local data and secrets

The default local database is a persistent H2 file under `%LOCALAPPDATA%\NIT-AI`; no database server or credentials are required. To use MySQL instead, create the `nit_ai` database. You can apply the optional current-schema bootstrap with a MySQL administrator:

```powershell
& $env:ComSpec /c 'mysql -u root -p < database\schema.sql'
```

For a clean database initialized from the full `database\schema.sql`, set `DB_BASELINE_VERSION=5` in `%LOCALAPPDATA%\NIT-AI\.env`; for a legacy database containing only the original `messages` table, keep the default baseline version 1. Before starting against any existing database, back it up and verify it matches the selected baseline; do not delete migration history or drop tables to recover from a migration error.

Provision a least-privilege application account and a separate migration account. The application account needs DML permissions; Flyway's migration account needs DDL and migration-history permissions. Then create the local environment file:

```powershell
$configDirectory = Join-Path $env:LOCALAPPDATA 'NIT-AI'
New-Item -ItemType Directory -Force $configDirectory | Out-Null
Copy-Item .\.env.example (Join-Path $configDirectory '.env')
notepad (Join-Path $configDirectory '.env')
```

When using MySQL, set `DB_URL`, `DB_DRIVER`, `DB_USERNAME`, and `DB_PASSWORD` for the runtime account and `DB_MIGRATION_USERNAME`/`DB_MIGRATION_PASSWORD` for Flyway. These accounts must be distinct. Leave unused AI/channel credentials blank. Add a provider key only if you intend to generate a live draft. Keep the populated file outside the project and do not share it.

**Verified MySQL setup:** Tested on Windows with **MySQL Server 8.0.46** (`127.0.0.1:3306`, using MySQL `8.4` CLI client) and JDK `25.0.2`. Separate `nitai_app@localhost` (runtime) and `nitai_migrator@localhost` (Flyway DDL: `CREATE, ALTER, INDEX, REFERENCES, SELECT, INSERT, UPDATE, DELETE ON nit_ai.*`) accounts were provisioned with `DB_BASELINE_VERSION=1` against the `nit_ai` schema, applying Flyway migrations `V2`–`V5` while preserving existing `messages` rows, and verified via `/api/v1/health`, `/api/v1/health/ready`, local account registration, and message create/read-back/delete.

For a protected browser deployment, configure the Auth0 SPA and API values described in [environment.md](./environment.md), then add the frontend origin to the Auth0 callback, logout, and web-origin allowlists. Enable each desired social connection in Auth0. The sign-in page offers Google, Microsoft, LinkedIn, GitHub, Facebook, email, and hosted signup; actual account availability follows the Auth0 tenant's connection and signup policies. Do not put Auth0 client secrets in frontend variables.

## 3. Start both applications

From the project root, install dependencies once and launch both applications:

```powershell
npm ci
npm ci --prefix .\frontend
npm run dev
```

Wait until backend and Vite report ready. Open `http://127.0.0.1:3000`, choose **Create account**, and register a username and a password of at least 12 characters. The local account is stored in the migrated application database with a BCrypt password hash. Optionally, configure a one-time bootstrap username/password in the protected local `.env`; the account is inserted only if that username does not already exist and its password is hashed before storage. The local profile is restricted to loopback and must never be used for remote deployment. If local sign-in returns `RESOURCE_NOT_FOUND`, restart the backend with `npm run dev` from the project root.

## 4. Smoke test the full local stack

Check process liveness:

```powershell
Invoke-RestMethod http://127.0.0.1:5000/api/v1/health
```

This endpoint does not check the database. Confirm database connectivity by listing messages:

```powershell
Invoke-RestMethod http://127.0.0.1:5000/api/v1/messages
```

The **Activity report** page shows the latest 100 persisted workspace events. The same data is available at `GET http://127.0.0.1:5000/api/v1/activity` in the local profile. Each API response includes an `X-Correlation-ID`; backend request logs are emitted as ECS JSON and include method, path, status, duration, and that ID, without request bodies or query strings. Activity history has no configured retention period yet.

Create a harmless local test message:

```powershell
$message = @{
  sender = 'Local test contact'
  channel = 'WhatsApp'
  messageText = 'Could you confirm the meeting time?'
} | ConvertTo-Json

$created = Invoke-RestMethod `
  -Method Post `
  -Uri 'http://127.0.0.1:5000/api/v1/messages' `
  -ContentType 'application/json' `
  -Body $message
$created
```

In **AI providers**, select a configured provider; then use **Approval inbox** to generate a draft. This step sends the message text to that external AI provider. Review the returned text, approve it, and verify approval alone does not send or call. Only test WhatsApp or Voice using a consenting test recipient and a dedicated provider account; those actions create real external activity.

The automated browser tests use mocked API responses and do not replace this local database smoke test. If an AI provider still reports its key missing after you add it, the running backend has not loaded a non-empty value; confirm the key is in the backend environment file (default `%LOCALAPPDATA%\NIT-AI\.env`) and restart the backend. Never move it into frontend configuration.

### Frontend workspace tabs

The workspace navigation separates routine work from operational follow-up:

- **Overview** summarizes message, review, and unresolved-action counts and links to the main workflows.
- **Approval inbox** creates messages and filters all, pending, approved, and rejected items. Outbound controls remain on approved drafts and require an international-format recipient.
- **AI providers** reports whether server-side keys are configured, with filters for configured and missing providers. Its chat panel uses the selected provider/model shown above it, sends prompts to that provider, and keeps the conversation only in the current page. Provider status is configuration presence, not a live health check.
- **Connected channels** reports Meta WhatsApp and Twilio Voice configuration status. Google Gmail, Microsoft Outlook, LinkedIn, Facebook Messenger, and GitHub appear only in an informational catalog as not integrated; no API call or data transfer is implemented for them.
- **Outbound actions** lists unresolved dispatches. Check the provider console before selecting a result; the confirmation checkbox is required before reconciliation. Recording an outcome does not contact or retry the provider.
- **Activity report** filters recent successful and failed workspace events. The report intentionally excludes message text, phone numbers, credentials, and provider response bodies.
- **Profile & account** shows Auth0 claims for hosted sessions or the local database account in local mode. Sign out revokes the local bearer session; profile edits and hosted passwords remain with the identity provider.

### Outbound action safety

The **Approval inbox** supplies an owner-scoped `Idempotency-Key` for each send/call and retains it in the browser tab while an outcome is unresolved. A `202` response means the action is still dispatching or requires reconciliation, not that delivery succeeded. A `503` with `actionState: UNKNOWN` means the provider may have accepted it: do not try with a fresh key. Use **Outbound actions** to inspect and reconcile after checking the provider console.

Inspect the recorded state with `GET /api/v1/outbound-actions/{actionId}` or recover unresolved records with `GET /api/v1/outbound-actions/unresolved`. For `UNKNOWN`, check the relevant Meta/Twilio provider console, then record the verified result with `PATCH /api/v1/outbound-actions/{actionId}/reconciliation` and an outcome of `SUCCEEDED` or `FAILED`. A process-interrupted `DISPATCHING` action can be reconciled only after two minutes. Reconciliation records the operator-confirmed result and never sends or retries anything. Only use real channel credentials and consenting test recipients for an explicitly approved manual staging check.

## 5. Stop and clean up

Press `Ctrl+C` in each terminal you started. If a port is occupied, identify the owning process before taking action:

```powershell
$listener = Get-NetTCPConnection -LocalPort 5000 -State Listen
$listener | Select-Object LocalAddress, LocalPort, OwningProcess
Get-Process -Id $listener.OwningProcess
```

Stop only a process you own and have confirmed is safe to stop. Do not kill processes by name or terminate an unknown listener.

## Troubleshooting

| Symptom | Check |
|---|---|
| Maven says no `spring-boot` plugin prefix | Run from this project root with `mvn -f .\backend\pom.xml spring-boot:run`, or use `scripts/start-backend.ps1`. |
| Maven reports Java release 25 unsupported | Check `mvn -v`; the JDK used by Maven must be 25. |
| Launcher says `.env` is missing | Create `%LOCALAPPDATA%\NIT-AI\.env` from `.env.example`; the project-local `.env` is intentionally not the default. |
| Backend cannot connect to MySQL | Confirm MySQL is running, `nit_ai.messages` exists, and the configured account has DML rights. |
| Health returns `UP` but messages fail | Health is process liveness only; inspect the database connection and test `GET /messages`. |
| Provider is shown as configured but draft generation fails | The status checks only whether a key is non-empty. Check account permissions, model ID, provider status, and network access without printing the key. |
| Port 5000 or 3000 is occupied | Identify the listener and stop it only if it belongs to a process you started. |
| WhatsApp/Voice action fails | Verify approved status, non-empty draft, international phone number, account permissions, sender IDs/numbers, and test-recipient eligibility. |

### Provider outages and ambiguous channel outcomes

- **AI provider outage (`502` / `503` / timeout)**: Draft generation and AI chat do not save partial or fabricated replies, and an `APPROVED` message is reset to `PENDING` before draft regeneration. Do not retry automatically in a loop; switch to another configured provider or wait until the upstream status recovers.
- **Rate limit (`429 RATE_LIMIT_EXCEEDED`)**: Respect the `Retry-After` header before retrying auth, AI, or outbound requests.
- **Ambiguous channel outcome (`503 OUTBOUND_ACTION_UNKNOWN`)**: Never issue a second send/call with a new `Idempotency-Key`. Inspect the Meta WhatsApp or Twilio Voice console for the target recipient/time window, then record `SUCCEEDED` or `FAILED` in **Outbound actions** (`PATCH /api/v1/outbound-actions/{actionId}/reconciliation`).
- **Database readiness failure (`/api/v1/health/ready` returns `503 DOWN`)**: Check MySQL/H2 availability and credentials before resuming traffic; `/api/v1/health` remains `200 UP` for process liveness.

## 5. Operational metrics & alerting

Authenticated operators can query `GET /api/v1/metrics` (requires valid session/JWT; returns zero secrets or message bodies) for:
- `databaseReadiness`: `READY` or `UNAVAILABLE`
- `http`: `totalRequests`, `clientErrorRequests`, `serverErrorRequests`, `serverErrorRate`, `avgLatencyMs`, `maxLatencyMs`
- `providers`: per-provider `successCount`, `failureCount`, `avgLatencyMs`, `status` (`UP` / `DEGRADED`)
- `outboundChannels`: `succeededCount`, `failedCount`, `unknownCount`, `dispatchingCount`

| Signal | Threshold | Severity | Owner | Response Steps |
|---|---|---|---|---|
| `/api/v1/health/ready` != `200 UP` | 2 consecutive checks | **SEV-1 (Critical)** | Backend / DB Operator | Verify MySQL availability, connection pool, and credentials; drain traffic until `READY`. |
| `http.serverErrorRate` | > `0.05` (5%) over 5 min | **SEV-2 (High)** | Backend On-Call | Inspect ECS JSON logs by `correlationId`; isolate failing endpoint or upstream dependency. |
| `providers.<id>.status` | `DEGRADED` (> 3 failures) | **SEV-2 (High)** | AI Integration Owner | Check upstream provider status/quota/key validity; switch active workspace provider if needed. |
| `outboundChannels.unknownCount` | > `0` for > 10 min | **SEV-2 (High)** | Operations Reviewer | Inspect Meta/Twilio console for the target window and reconcile via **Outbound actions**. |

Do not paste `.env` contents or full provider logs into an issue. See [environment](./environment.md), [security](./security.md), [backup-and-restore](./backup-and-restore.md), and [accessibility-review](./accessibility-review.md).
