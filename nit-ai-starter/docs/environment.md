# Environment configuration

Use [`.env.example`](../.env.example) as the variable-name and default-value source. It contains placeholders only. For local development, keep the populated file at `%LOCALAPPDATA%\NIT-AI\.env`, outside the OneDrive project directory.

## Variables

| Variable | Required | Purpose / default |
|---|---:|---|
| `DB_URL` | No | Local launcher defaults to a persistent H2 database under `%LOCALAPPDATA%\NIT-AI`; set a JDBC URL to select MySQL |
| `DB_DRIVER` | No | JDBC driver; inferred for MySQL by the launcher, otherwise `org.h2.Driver` for local H2 |
| `DB_USERNAME`, `DB_PASSWORD` | MySQL only | Runtime database identity; never commit or print the password |
| `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD` | MySQL only | Dedicated Flyway identity with schema-change permissions; distinct from the runtime account |
| `DB_BASELINE_VERSION` | No | Defaults to `1` for the original messages-only schema; set to `5` only after manually applying the complete current `database/schema.sql` |
| `LOCAL_ACCOUNT_BOOTSTRAP_USERNAME`, `LOCAL_ACCOUNT_BOOTSTRAP_PASSWORD` | Optional local only | If both are set, the loopback app creates the account once on first startup and stores only a BCrypt password hash; values must remain in the protected local `.env` |
| `AUTH_ISSUER_URI` | Protected profiles | Exact HTTPS Auth0 issuer URI, including its trailing slash |
| `AUTH_AUDIENCE` | Protected profiles | Exact API audience configured in Auth0 |
| `AUTH_OWNER_SUBJECT` | Protected profiles | Exact immutable Auth0 `sub` claim for the one authorized owner |
| `APP_CORS_ALLOWED_ORIGINS` | No | Comma-separated exact browser origins; wildcard origins are rejected |
| `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID`, `VITE_AUTH0_AUDIENCE` | Protected browser deployment | Public Auth0 tenant/client/API identifiers used by the SPA; never put client secrets in Vite variables |
| `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `GEMINI_API_KEY`, `DEEPSEEK_API_KEY`, `PERPLEXITY_API_KEY`, `NVIDIA_API_KEY` | No | Optional server-side credentials; configure only providers you intend to use |
| `OPENAI_MODEL`, `ANTHROPIC_MODEL`, `GEMINI_MODEL`, `DEEPSEEK_MODEL`, `PERPLEXITY_MODEL`, `NVIDIA_MODEL` | No | Provider-specific model identifiers; defaults are in `.env.example` and may need provider-side updates |
| `META_WHATSAPP_ACCESS_TOKEN` | No | Meta WhatsApp Business Cloud API token |
| `META_WHATSAPP_PHONE_NUMBER_ID` | No | Meta WhatsApp sender phone-number ID |
| `META_WHATSAPP_GRAPH_VERSION` | No | Graph API version; default is in `.env.example`, verify it remains supported before live use |
| `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` | No | Twilio Voice account credentials and caller number |
| `NIT_AI_ENV_FILE` | No | PowerShell launcher override for the local `.env` path; not a Spring property |
| `NIT_AI_DATA_DIR`, `NIT_AI_CACHE_DIR` | No | Local data and cache directories; default to `%LOCALAPPDATA%\NIT-AI\data` and `%LOCALAPPDATA%\NIT-AI\cache` |
| `SPRING_CACHE_TYPE`, `CACHE_TTL_SECONDS`, `CACHE_MAX_SIZE` | No | Spring cache backend (`simple`, `caffeine`, `redis`, `none`; default `simple`) and cache sizing defaults |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`, `REDIS_SSL` | Redis cache only | Optional Redis connection settings when `SPRING_CACHE_TYPE=redis` |
| `SERVER_PORT`, `SERVER_ADDRESS`, `NIT_ALLOW_LAN_ACCESS` | No | Backend HTTP port (`5000`), bind address, and explicit local LAN opt-in |
| `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE`, `DB_CONNECTION_TIMEOUT_MS` | No | HikariCP connection pool sizing (`10`, `2`, `30000` ms) |
| `SESSION_TOKEN_TTL_SECONDS`, `JWT_CLOCK_SKEW_SECONDS`, `ENCRYPTION_MASTER_KEY` | No | Local session TTL, JWT clock skew, and optional encryption master key |
| `AI_REQUEST_TIMEOUT_MS`, `AI_MAX_TOKENS`, `AI_TEMPERATURE` | No | Shared AI provider request timeout (`30000` ms), max tokens, and temperature |
| `META_WHATSAPP_APP_SECRET` | No | Optional Meta WhatsApp webhook/app secret |
| `LOG_LEVEL_APP`, `LOG_LEVEL_SECURITY`, `LOG_STRUCTURED_FORMAT` | No | Application (`INFO`), Spring Security (`WARN`), and console log format (`ecs`) |
| `VITE_API_BASE_URL` | No | Frontend API base URL; default `http://127.0.0.1:5000/api/v1` |

An AI provider is usable only when its API key is configured. WhatsApp requires both Meta values; Voice requires all three Twilio values. Status endpoints only check for non-empty values.

## Auth0 social sign-in setup

Create an Auth0 Single Page Application and API, then configure the public SPA values in `frontend/.env`: the tenant domain, SPA client ID, and API audience. Configure the backend `AUTH_ISSUER_URI`, `AUTH_AUDIENCE`, and `AUTH_OWNER_SUBJECT` for protected-profile use. Add the local frontend URL to Auth0's allowed callback, logout, and web-origin lists. Add the `providers:chat` API permission to the Auth0 API and grant it to the SPA client to enable chat in protected profiles.

Enable the Auth0 connections used by the hosted sign-in page: `google-oauth2`, `windowslive` (Microsoft Account), `linkedin`, `github`, and `facebook`. The email and Create account actions use Auth0 Universal Login and the tenant's database-connection/signup policy. A visible button is not proof that its connection is enabled; configure provider client credentials only in the Auth0 dashboard. Auth0 settings exposed through `VITE_*` are public identifiers, never client secrets.

The current backend authorizes one exact `AUTH_OWNER_SUBJECT`; a newly registered or different social identity does not automatically gain access to messages. To use multiple sign-in methods for the same owner, configure Auth0 account linking so the resulting token retains the authorized owner subject. General public multi-user workspaces are not supported.

## Loading and precedence

`scripts/start-backend.ps1` reads `%LOCALAPPDATA%\NIT-AI\.env` (and profile-specific `.env.<profile>` overrides when `NIT_AI_ENV_FILE` is not set). It accepts only documented variables, supports `export KEY=value`, inline `#` comments, and `${VAR:-default}` interpolation, rejects duplicate keys and placeholder secret values, ensures `NIT_AI_DATA_DIR` and `NIT_AI_CACHE_DIR` exist, and preserves variables already set in the current process. Therefore, process-level variables take precedence over file values. A local run without `DB_URL` uses a persistent H2 database and needs no database credentials; selecting MySQL requires separate non-empty runtime and migration credentials.

Flyway runs before the application starts. MySQL migrations require a separate identity; there is no fallback to the runtime account. Do not grant DDL privileges to the runtime application identity.

The backend launcher selects the `local` profile only when no profile is explicitly set; `application.properties` also uses `local` as Spring's safe default when no profile is active. It binds to `127.0.0.1` and rejects non-loopback or combined-profile use. Local users sign up through the landing page; usernames, display names, and BCrypt password hashes are stored in `local_accounts`. There is no built-in local account or password. If both `LOCAL_ACCOUNT_BOOTSTRAP_USERNAME` and `LOCAL_ACCOUNT_BOOTSTRAP_PASSWORD` are configured in the protected `.env`, the backend inserts that account once on startup if its username is not already present; it never overwrites an existing DB password. The local session is an in-memory bearer token, expires after eight hours, and is revoked at logout or backend restart. Protected deployments must explicitly activate a non-local profile and require all three `AUTH_*` values; the default profile is intentionally loopback-only. The launcher uses JDK 25, selecting an installed JDK 25 under `%LOCALAPPDATA%\jdks` if the current `JAVA_HOME` does not point to version 25. The frontend uses local signup/login on loopback without Auth0; elsewhere it shows a configuration error if any `VITE_AUTH0_*` setting is absent.

Spring Boot can also read environment variables supplied directly by the process or deployment platform. Running `mvn spring-boot:run` directly uses the safe local profile default but does not load `%LOCALAPPDATA%\NIT-AI\.env`; its H2 fallback is in-memory. Use `npm run dev` (which invokes the launcher) for persistent local data and secret-file loading. If local login returns `RESOURCE_NOT_FOUND`, the running server has an explicitly activated non-local profile or is stale; restart the backend with `npm run dev`.

If the AI providers page says NVIDIA is unconfigured, the backend process has no non-empty `NVIDIA_API_KEY` value. The expected variable is already present in the root `.env.example`, with `NVIDIA_MODEL=meta/llama-3.3-70b-instruct`; add the key to `%LOCALAPPDATA%\NIT-AI\.env` and restart the backend. Do not place it in `frontend/.env` or any `VITE_*` variable. The status endpoint checks configuration presence, not whether the key is valid. The AI chat uses the configured model and reports provider errors without returning a fabricated answer.

For the frontend, copy `frontend/.env.example` to `frontend/.env` only when overriding the API base URL. Do not put provider or database credentials in frontend environment files: Vite variables are bundled for browser access.

## Secret handling

- Use one key per provider and least-privilege database credentials.
- Keep local secrets outside synced folders and source control.
- Never paste credentials into chat, issue trackers, logs, or screenshots.
- Rotate a credential immediately if it was exposed; deleting a file from the working tree does not revoke it.
- For deployment, inject secrets from the platform's secret manager. Do not deploy a plaintext `.env` file.

See [security](./security.md) and [operations](./operations.md).
