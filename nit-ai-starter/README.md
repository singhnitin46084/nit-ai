# NIT AI – Personal AI Assistant

Beginner-friendly starter for a personal multi-AI assistant.

## First milestone
- React + Vite workspace UI with overview, approval inbox, provider/channel status, outbound operations, and activity pages
- Java 25 (LTS) + Spring Boot 4.2.1 REST backend
- Auth0 OIDC authentication for protected profiles; loopback-only local username sign-up and login backed by the application database
- Auth0-hosted Google, Microsoft, LinkedIn, GitHub, Facebook, and email sign-in options
- Interactive AI chat and draft generation through ChatGPT, Claude, Gemini, DeepSeek, Perplexity, or NVIDIA NIM
- Approval-first WhatsApp Business and Twilio Voice actions
- Sample inbox and manual review before any external send or call

## Software needed
- JDK 25 (LTS)
- Maven 3.6.3 or later
- Node.js 22.12 or later (Node 22 LTS recommended)
- MySQL Server only if you want to use MySQL instead of the local H2 development database
- VS Code

Gmail, LinkedIn and React Native are later milestones. API credentials are read by the backend from environment variables; never put keys in frontend code or commit them to Git.

See [PRD.md](./PRD.md) for product scope, scenarios, requirements, and success criteria.
See [TODO.md](./TODO.md) for the requirement-traceable implementation backlog.
See [CHANGELOG.md](./CHANGELOG.md) for notable changes. Project-specific agent skills are in `.agents/skills/` (and `.github/skills/`) at the parent workspace root.
See [docs/README.md](./docs/README.md) for the architecture, API, security, environment, testing, operations, and deployment guides.
See [AGENTS.md](./AGENTS.md) for project agent rules, including truthful test and integration reporting.

## Tests

From the `nit-ai-starter` project root:

```powershell
mvn -f .\backend\pom.xml test
npm test --prefix .\frontend
npm run build --prefix .\frontend
```

Backend tests use isolated test infrastructure; frontend tests stub backend responses. Tests must not use real provider credentials or send real messages/calls.

## Environment setup
1. Keep backend secrets outside the project folder, especially if the project is inside OneDrive or another synced folder. In PowerShell, create the per-user local config file from the example:

```powershell
$configDirectory = Join-Path $env:LOCALAPPDATA 'NIT-AI'
New-Item -ItemType Directory -Force $configDirectory | Out-Null
Copy-Item .env.example (Join-Path $configDirectory '.env')
notepad (Join-Path $configDirectory '.env')
```

2. Local development uses a persistent H2 database in `%LOCALAPPDATA%\NIT-AI` by default; MySQL is optional. Add only the AI/channel keys you intend to use. To use MySQL, configure `DB_URL`, `DB_DRIVER`, and the separate runtime/migration accounts in the local `.env`.
3. Flyway applies versioned schema migrations when the backend starts; [`database/schema.sql`](./database/schema.sql) is an optional MySQL bootstrap. See [`database/README.md`](./database/README.md) for MySQL permissions, migration adoption, and backup requirements.
4. Optionally configure the frontend API address. For protected deployments, also set the public Auth0 domain, client ID, and API audience in the frontend env file:

```powershell
Copy-Item .\frontend\.env.example .\frontend\.env
```

The default backend environment file is `%LOCALAPPDATA%\NIT-AI\.env`; set the process variable `NIT_AI_ENV_FILE` if you need to use a different local path. The frontend API URL defaults to `http://127.0.0.1:5000/api/v1`. The backend launcher accepts only documented environment variable names, rejects duplicates and placeholder secrets, and does not print secret values. Existing process-level environment variables take precedence over values in the file.

Local `.env` files are plaintext and are for development only. Do not store them inside synced project folders, commit, email, or share them. If a credential is exposed, revoke/rotate it with its provider. For deployed environments, inject secrets through the platform's secret manager or protected deployment-secret mechanism; do not deploy a `.env` file.

## Windows setup
1. Extract this ZIP to a simple path such as `C:\Projects\NIT-AI`.
2. Open that `NIT-AI` folder in VS Code (`File > Open Folder`).
3. In a terminal, check installations:

```powershell
java -version
javac -version
mvn -v
node -v
npm -v
```

If Java 25 is installed but `java -version` still reports an older JDK, set `JAVA_HOME` to the JDK 25 installation and add its `bin` directory to `PATH` for the terminal.

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-25"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
mvn -v
```

4. From the project root, install the two lockfile-managed npm dependency sets once:

```powershell
npm ci
npm ci --prefix .\frontend
```

5. Start the full local application (backend and frontend) from the project root:

```powershell
npm run dev
```

The backend defaults to the loopback-only profile and a persistent H2 database when started by the project launcher. Open `http://127.0.0.1:3000` and create a local account; the password is stored only as a BCrypt hash in the database. The local profile cannot be used on a remote host. Protected deployments must explicitly activate a protected Spring profile and configure Auth0 issuer/audience/owner-subject settings, route scopes, and matching frontend configuration. Running Maven directly defaults safely to loopback local auth but does not load the protected environment file and uses the profile's in-memory H2 fallback; use `npm run dev` for the persistent local database.

Model IDs can be overridden with `OPENAI_MODEL`, `ANTHROPIC_MODEL`, `GEMINI_MODEL`, `DEEPSEEK_MODEL`, `PERPLEXITY_MODEL`, and `NVIDIA_MODEL`. Generate an NVIDIA API key from the [NVIDIA API catalog](https://build.nvidia.com/) and store it only as `NVIDIA_API_KEY` in your local env file; NVIDIA NIM uses its OpenAI-compatible chat completions endpoint. Meta's Graph API version can be overridden with `META_WHATSAPP_GRAPH_VERSION`.

6. Check backend health at: http://127.0.0.1:5000/api/v1/health

## Stop servers
Click each terminal and press `Ctrl + C`.

## Troubleshooting
- `mvn is not recognized`: install Maven and add its `bin` directory to Windows PATH; then close/reopen VS Code.
- `java is not recognized`: install JDK 25 and set `JAVA_HOME` / PATH; reopen the terminal.
- `No plugin found for prefix 'spring-boot'`: run Maven from the backend project folder (the folder containing `pom.xml`), or use the `-f` command above from its parent folder.
- Local startup uses file-backed H2 without requiring `.env` or MySQL. To use MySQL, verify the server, database, distinct application/migration accounts, and `DB_URL`/`DB_DRIVER`/credentials.
- `release version 25 not supported`: Maven is using an older JDK; set `JAVA_HOME` and `PATH` to JDK 25 in that terminal, then confirm with `mvn -v`.
- AI provider actions require the matching provider API key. The API keys remain on the backend; the UI shows whether each provider is configured.
- NVIDIA draft generation requires an NVIDIA API key with access to the configured NVIDIA NIM model. The default model can be overridden with `NVIDIA_MODEL`.
- WhatsApp sending requires a Meta WhatsApp Business Cloud API token and phone-number ID. Twilio calling requires an account SID, auth token, and caller number. Enter recipients in international format (for example `+14155552671`).
- `npm is not recognized`: install Node.js 22 LTS; reopen the terminal.
- Port 5000 or 3000 is busy: identify the process using the port and stop only a process you own; do not run two copies on the same port.
- If the frontend says Backend offline, confirm the backend terminal is still running and the health URL returns JSON.

## Folder guide
- `frontend/src/App.jsx`: main React screen
- `frontend/src/style.css`: dashboard styling
- `frontend/src/services/api.js`: frontend-to-backend HTTP calls
- `backend/src/main/java/com/nitai/NitAiApplication.java`: Spring Boot entry point
- `backend/src/main/java/com/nitai/controller/`: REST controllers
- `database/schema.sql`: local MySQL schema bootstrap (manual, non-migrating)
- `docs/`: product-supporting architecture, API, operations, testing, security, and deployment guides
- `mobile/`: React Native app will be added in the mobile milestone

## Learning note
Generated drafts are not sent automatically. An approved message must still be explicitly sent via WhatsApp or used to place a Twilio call, and a recipient number must be entered. Real use requires provider accounts, valid credentials, recipient consent, and compliance with the relevant platform rules. WhatsApp messages may also require an approved template when the recipient is outside the customer-service messaging window.
