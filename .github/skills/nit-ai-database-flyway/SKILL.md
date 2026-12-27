---
name: nit-ai-database-flyway
description: >-
  Use this skill when adding or modifying Flyway database migrations, JPA
  entities, or MySQL bootstrap scripts in nit-ai-starter.
---

# NIT AI Database & Flyway Migrations

Use this skill when changing database tables, columns, indexes, or Flyway migrations.

## Current Schema & Migrations

- **Location:** `nit-ai-starter/backend/src/main/resources/db/migration/`
  - `V1__create_messages.sql`: Initial `messages` table.
  - `V2__require_message_status_and_timestamp.sql`: Enforces non-null `status` and `created_at` while preserving existing rows.
  - `V3__create_activity_events.sql`: Audit/activity events table (no secrets or message bodies).
  - `V4__create_outbound_actions.sql`: Idempotent `outbound_actions` table and indexes.
  - `V5__create_local_accounts.sql`: `local_accounts` table for loopback local auth (BCrypt hashes).
- **Optional MySQL Bootstrap:** `nit-ai-starter/database/schema.sql` mirrors the current schema for manual MySQL setup with `spring.flyway.baseline-version` (`DB_BASELINE_VERSION`).

## Rules

- **Forward-only migrations:** Never edit an already-applied `V*__*.sql` migration file. Always add a new `V<N+1>__<description>.sql` migration.
- **Hibernate validation:** `spring.jpa.hibernate.ddl-auto=validate` is enabled; every JPA entity change must match the Flyway migration exactly.
- **H2 + MySQL compatibility:** Migrations must run cleanly on both H2 (`MODE=MySQL;DATABASE_TO_LOWER=TRUE`) and MySQL 8.0.
- **Separate accounts:** Runtime (`DB_USERNAME`/`DB_PASSWORD`) and Flyway migration (`DB_MIGRATION_USERNAME`/`DB_MIGRATION_PASSWORD`) credentials are kept separate for MySQL.
- **Backup before non-disposable changes:** Never run destructive database changes or reset credentials without explicit authorization.

## Verification

Run the backend test suite (which executes Flyway migrations and `ddl-auto=validate` against H2 MySQL mode):

```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\jdks\jdk-25.0.2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn -f nit-ai-starter/backend/pom.xml test
```
