# Backup, Restore, and Retention Operations

This document defines backup, encryption, access control, recovery objectives, and incident procedures for the **NIT AI** MySQL database (`nit_ai`).

## 1. Recovery Objectives & Schedule

| Parameter | Target | Notes |
|---|---|---|
| **RPO (Recovery Point Objective)** | 24 hours (or 1 hour with binlog) | Daily logical snapshot (`mysqldump --single-transaction`) plus MySQL binary logs in production. |
| **RTO (Recovery Time Objective)** | 60 minutes | Time to provision target schema, restore snapshot, verify Flyway history, and pass `/api/v1/health/ready`. |
| **Backup Frequency** | Daily automated snapshot | Retain 7 daily, 4 weekly, and 3 monthly encrypted backups (aligned with `docs/privacy-and-retention.md`). |
| **Encryption & Access** | AES-256 at rest, TLS in transit | Backups are encrypted before off-host storage; restore access is restricted to designated database operators. |

## 2. Backup & Isolated Restore Verification

### Create a consistent snapshot

Run with a dedicated backup account (or `nitai_app` locally) using `--single-transaction` so InnoDB tables (`messages`, `activity_events`, `outbound_actions`, `local_accounts`, `flyway_schema_history`) remain consistent without locking reads:

```powershell
mysqldump --protocol=TCP -h 127.0.0.1 -P 3306 -u <backup_user> -p `
  --single-transaction --routines --triggers nit_ai > nit_ai_backup.sql
```

### Restore to an isolated verification database

1. With a DBA-provisioned target database (e.g., `nit_ai_restore_test`):
   ```powershell
   mysql --protocol=TCP -h 127.0.0.1 -P 3306 -u <dba_user> -p -e "CREATE DATABASE IF NOT EXISTS nit_ai_restore_test;"
   Get-Content nit_ai_backup.sql -Raw | mysql --protocol=TCP -h 127.0.0.1 -P 3306 -u <dba_user> -p nit_ai_restore_test
   ```
2. Verify schema, Flyway history, and row counts:
   ```sql
   SHOW TABLES IN nit_ai_restore_test;
   SELECT version, description, success FROM nit_ai_restore_test.flyway_schema_history ORDER BY installed_rank;
   SELECT COUNT(*) FROM nit_ai_restore_test.messages;
   SELECT COUNT(*) FROM nit_ai_restore_test.outbound_actions;
   ```
3. Drop `nit_ai_restore_test` and remove temporary plaintext `.sql` files after verification.

### Recorded Verification Evidence

- **2026-12-27 (Local MySQL Server `8.0.46` on `127.0.0.1:3306`):** Verified `mysqldump --single-transaction --routines --triggers nit_ai` produced a valid `16,598`-byte snapshot. Isolated target database creation (`nit_ai_restore_test`) requires a DBA-privileged account because `nitai_app@localhost` is intentionally scoped to `nit_ai.*` only; full isolated restore rehearsal with a DBA account remains an operational deployment prerequisite.

## 3. Incident Response Procedures

- **Data corruption or accidental deletion:** Stop write traffic (or disable app instances), snapshot current state for forensics, restore the latest verified backup to an isolated DB, inspect affected rows (`messages`, `outbound_actions`, `activity_events`), and replay or recover forward without losing `outbound_actions` idempotency records.
- **Credential compromise:** Rotate compromised DB/API/Auth0 secrets in the secret manager immediately, revoke active sessions/tokens, audit `activity_events` and ECS request logs by `correlationId`, and restart instances with new credentials.
- **Restore failure:** Escalate to the database owner, validate backup checksum/decryption key, fall back to the previous verified snapshot, and do not point production traffic at a partially restored schema until `/api/v1/health/ready` returns `UP` and `flyway_schema_history` validates cleanly.
