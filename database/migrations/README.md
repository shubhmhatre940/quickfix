# Database Migrations (Flyway)

Single source of truth for all PostgreSQL + PostGIS schema changes.

## Rules

- **Flyway-only schema changes**: Never modify staging or production schemas manually.
- **Naming convention**: `V<version>__<snake_case_description>.sql` (e.g., `V001__enable_postgis_and_core_users.sql`).
- **Immutability**: Never edit a migration file after it has been applied to a shared environment; create a new versioned migration instead.
- **Data standards**:
  - `UUID` primary keys.
  - `TIMESTAMPTZ` for all timestamps.
  - Integer paise (`BIGINT` / `INTEGER`) for all monetary amounts — never `FLOAT`, `REAL`, or `DOUBLE PRECISION` for money.
  - PostGIS `GEOGRAPHY(POINT, 4326)` for location points and `GIST` spatial indexes.
  - Least-privilege database roles (separate migration, runtime, read-only analytics, and backup roles).

## Status

No migration scripts yet. Initial schema migrations will begin in **Phase 1**.
