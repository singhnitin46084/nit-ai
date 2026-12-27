# NIT AI database

The backend uses Flyway versioned migrations. The loopback-only local profile defaults to a persistent H2 database under `%LOCALAPPDATA%\NIT-AI`; protected deployments can use MySQL by configuring `DB_URL` and separate credentials. Flyway applies migrations before Hibernate validates the mapped schema. Hibernate does not create or alter tables.

## Local setup

1. For local testing, no database server setup is required; the launcher creates and migrates its H2 database automatically. To use a new MySQL database, install and start MySQL Server, apply the optional bootstrap schema, and set `DB_BASELINE_VERSION=5` in the local `.env` because the script creates the complete current schema:

   ```powershell
   & $env:ComSpec /c 'mysql -u root -p < database\schema.sql'
   ```

   For a pre-existing database containing only the original `messages` table, keep the default baseline version 1 so Flyway applies the later migrations.
2. Provision two database identities:
   - The application account needs only `SELECT`, `INSERT`, `UPDATE`, and `DELETE` on the `nit_ai.messages`, `nit_ai.activity_events`, and `nit_ai.outbound_actions` tables, plus `SELECT`, `INSERT`, and `UPDATE` on `nit_ai.local_accounts`.
   - The migration account needs the DDL and history-table permissions required by Flyway (`CREATE`, `ALTER`, `INDEX`, `SELECT`, `INSERT`, `UPDATE`, and `DELETE`) on the `nit_ai` schema.

   Example for a new local MySQL installation (replace both placeholders with different strong passwords):

   ```sql
   CREATE USER 'nitai_app'@'localhost' IDENTIFIED BY '<app-password>';
   GRANT SELECT, INSERT, UPDATE, DELETE ON nit_ai.messages TO 'nitai_app'@'localhost';
   GRANT SELECT, INSERT, UPDATE, DELETE ON nit_ai.activity_events TO 'nitai_app'@'localhost';
   GRANT SELECT, INSERT, UPDATE, DELETE ON nit_ai.outbound_actions TO 'nitai_app'@'localhost';
   GRANT SELECT, INSERT, UPDATE ON nit_ai.local_accounts TO 'nitai_app'@'localhost';

   CREATE USER 'nitai_migrator'@'localhost' IDENTIFIED BY '<migration-password>';
   GRANT CREATE, ALTER, INDEX, SELECT, INSERT, UPDATE, DELETE
     ON nit_ai.* TO 'nitai_migrator'@'localhost';
   ```

3. Set both account pairs in `%LOCALAPPDATA%\NIT-AI\.env`: `DB_USERNAME`/`DB_PASSWORD` for the runtime account and `DB_MIGRATION_USERNAME`/`DB_MIGRATION_PASSWORD` for Flyway. The migration credentials are required; they are never silently replaced with the runtime account. Set `DB_BASELINE_VERSION=5` only after applying the full `database/schema.sql`; do not use it for a legacy messages-only database.
4. Start the backend and verify `/api/v1/health` and a database-backed `/api/v1/messages` request.

## Existing database adoption and upgrades

Flyway creates new databases' tables from `backend/src/main/resources/db/migration`. For a non-empty database without Flyway history, the default baseline is version 1: this assumes the existing `messages` table matches the original manual schema in `V1__create_messages.sql`, then Flyway applies later migrations. If the full current `database/schema.sql` was applied manually, set `DB_BASELINE_VERSION=5` so Flyway records the current-schema baseline instead of rerunning migrations that create existing tables.

Before the first migration on any database with data, take and verify a backup and confirm the tables match the selected documented baseline. A migration failure must be investigated; do not delete `flyway_schema_history`, drop tables, or re-baseline a populated schema to force startup. `database/schema.sql` is an optional bootstrap for a new MySQL database and mirrors the latest schema; versioned migrations are the upgrade authority.

Production migration rollout, backup/restore rehearsal, and rollback policy still require the release gates in [deployment readiness](../docs/deployment.md). Migrations are forward-only; a correction should use a new migration rather than rewriting an applied one.

The application stores message text, generated drafts, and local account usernames/display names/password hashes in the database. Passwords are never stored in plaintext. Treat the database as sensitive data and apply the retention and access rules in [the security guide](../docs/security.md). Oracle SQL practice is unrelated to this MySQL application database.
