# ADR-0002: PostgreSQL + PostGIS, Integer Paise Currency, and Flyway-Only Migrations

- **Status**: Accepted
- **Date**: 2026-12-07
- **Plan Reference**: Plan V2.0, Sections 1.4, 11, 11.2, 11.3, 13.2, 14, Appendix A.5

## Context

QuickFix requires ACID transactions for first-valid dispatch acceptance and commission ledger accounting, geospatial queries for nearby technician matching and service-area coverage, exact Indian Rupee financial calculations, and strict database security against unauthorised access or schema drift.

## Decision

1. **PostgreSQL + PostGIS as sole system of record**: All domain state, transactional outbox rows, financial ledgers, audit logs, and geospatial coordinates (`GEOGRAPHY(POINT, 4326)` with `GIST` indexes) reside in PostgreSQL + PostGIS. Frontends never connect directly to PostgreSQL.
2. **Standard column conventions**: Use `UUID` primary keys, `TIMESTAMPTZ` for all event/audit timestamps, and **integer paise** (`BIGINT`/`INTEGER`) for all monetary fields. Floating-point types (`float`/`double`/`REAL`/`DOUBLE PRECISION`) are prohibited for money.
3. **Flyway-only schema evolution**: All DDL changes live as versioned SQL scripts in `database/migrations/`. Manual production schema edits and editing already-applied migrations are forbidden.
4. **Least-privilege DB security**: Separate database roles for migrations, application runtime, read-only analytics, and backups; private network placement only; parameterised queries only; TLS for remote connections; encrypted backups with periodic restore testing.

## Consequences

### Positive
- Eliminates binary floating-point rounding bugs in commission calculations and weekly statement totals.
- Native PostGIS `GIST` indexing supports sub-500 ms p95 pilot matching queries alongside ACID dispatch locks in one database.
- Reproducible schema history verified in CI via Testcontainers with PostGIS.

### Negative / Trade-offs
- Developers must convert between integer paise and formatted INR display strings at UI/API boundaries cleanly and consistently.
- Test suites require Docker/Testcontainers (PostGIS image) for full integration and concurrency coverage.
