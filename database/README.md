# QuickFix Database Operations & Least-Privilege Roles

PostgreSQL 16 + PostGIS 3.4 is the sole system of record for QuickFix.

## Directory Contents

- [`migrations/`](migrations/README.md) — Flyway SQL migrations (`V<version>__<description>.sql`), the only permitted way to alter database schemas.
- [`seed/`](seed/README.md) — Synthetic development seed scripts only (never real PII or KYC).
- [`roles.sql`](roles.sql) — Idempotent least-privilege PostgreSQL role provisioning script.

## Least-Privilege Roles (`database/roles.sql`)

| Role | Purpose | Privileges |
| --- | --- | --- |
| `quickfix_migrator` | Flyway DDL migrations | `USAGE, CREATE` on `public`, owns migrated tables and sequences |
| `quickfix_app` | Spring Boot runtime | `SELECT, INSERT, UPDATE, DELETE` on operational tables; **`SELECT, INSERT` only** on `audit_logs` (append-only); zero DDL |
| `quickfix_readonly` | Read-only analytics | `SELECT` on non-sensitive tables; explicitly denied `technician_credentials`, `auth_sessions`, and sensitive columns (`password_hash`, `totp_secret_encrypted`, `email`, `phone_e164`) on `users` |
| `quickfix_backup` | Automated `pg_dump` backups | `SELECT` on all tables and sequences; zero writes or DDL |

## How to Run `database/roles.sql`

Pass passwords strictly via environment variables — never commit real credentials:

```bash
psql -h 127.0.0.1 -p 5432 -U "$POSTGRES_SUPERUSER" -d "$POSTGRES_DB" \
  -v migrator_password="$POSTGRES_MIGRATION_PASSWORD" \
  -v app_password="$POSTGRES_APP_PASSWORD" \
  -v readonly_password="$POSTGRES_READONLY_PASSWORD" \
  -v backup_password="$POSTGRES_BACKUP_PASSWORD" \
  -f database/roles.sql
```

Re-run `database/roles.sql` after applying new Flyway migrations (or after V1 initial migration) so table-specific revocations (`audit_logs`, `technician_credentials`, `auth_sessions`, `users`) are enforced on newly created tables.

## Local Docker Convenience

In local Docker Compose (`infrastructure/docker/docker-compose.yml`), PostgreSQL binds strictly to `127.0.0.1:5432` (never publicly exposed) and runs an initialisation hook that enables PostGIS/pgcrypto and executes `database/roles.sql` using your local `.env` credentials.
