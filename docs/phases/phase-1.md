# Phase 1 Plan — Repository & Security Foundation

- **Branch**: `phase/1-foundation` (branched from `main`)
- **Date**: 2026-12-08
- **Plan Reference**: Plan V2.0 Sections 10, 11, 13, 14, 15.1
- **Governance Inputs**: [`docs/ENGINEERING_RULES.md`](../ENGINEERING_RULES.md), [`docs/decision-register.md`](../decision-register.md), [`docs/go-live-blockers.md`](../go-live-blockers.md)
- **Scope**: Production-quality repository, database, security, observability, frontend shell, Docker, and CI foundations only — **no business features yet**.

## Deliverables

1. **Backend Modular Monolith Foundation (`backend/spring-boot`, Java 21, Spring Boot 3.4, Maven Wrapper)**:
   - Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/*`), Spotless (Palantir 4-space Java format), Checkstyle, OpenAPI (Springdoc), Actuator health/liveness/readiness probes.
   - All 17 Section 10.2 module packages under `com.quickfix.*` (`identity`, `audit`, `admin` active; remaining 14 documented module packages cleanly structured) plus `com.quickfix.shared` cross-cutting infrastructure.
   - **ArchUnit tests** failing the build if any module imports another module's repository, breaks layered dependency direction (`controller -> application -> domain -> repository/adapter`), uses field injection, or exposes JPA `@Entity` classes from controllers.
   - Environment-variable configuration across `local`, `test`, `staging`, and `production` profiles with fail-fast `@Validated` `@ConfigurationProperties`.
2. **Database Foundation (`database/`)**:
   - Flyway `V1__foundation_schema.sql` (`postgis`, `pgcrypto`, `roles`, `users`, `technician_credentials`, `auth_sessions`, `audit_logs`, `platform_runtime_flags`; UUID primary keys, `TIMESTAMPTZ`, zero floating-point money columns).
   - `database/roles.sql` + `database/README.md` creating least-privilege roles (`quickfix_migrator`, `quickfix_app`, `quickfix_readonly`, `quickfix_backup`) with append-only `audit_logs` permissions for runtime.
3. **Authentication, RBAC, Audit & Observability**:
   - Separate `/api/admin/**` (Argon2id password + RFC 6238 TOTP MFA) and `/api/technician/**` (Argon2id password) auth flows.
   - Separate `HttpOnly`, `SameSite` cookies per channel with short-lived JWT access tokens + rotating SHA-256 hashed refresh tokens (reuse detection revokes token family), session expiry, lockout after repeated failures, and rate limiting on login/refresh.
   - Cookie-based CSRF protection (`XSRF-TOKEN` / `X-XSRF-TOKEN`), restricted CORS per configured origin, and security headers.
   - Deny-by-default Spring Security with method-level RBAC (`SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`, `READ_ONLY_ANALYST`, `TECHNICIAN`).
   - Append-only `AuditService` (`actor`, `role`, `action`, `object`, `before/after` JSON diff, `reason`, `timestamp`, `correlation_id`, `IP`, `session_id`).
   - Global exception handler, Bean Validation, correlation IDs, structured JSON logging with PII/phone/UPI/GPS/credential redaction, and OpenAPI JSON export to `docs/api-contracts/openapi.json`.
4. **Separate Frontend Shells (`frontend/`)**:
   - `frontend/admin-dashboard` (Vite + React + TS strict): login page (email + password + TOTP MFA), backend-verified protected-route shell, placeholder dashboard with `TEST MODE` banner, ESLint, Prettier, Vitest tests.
   - `frontend/technician-portal` (Vite + React + TS strict, mobile-first): login page (phone + password), backend-verified protected-route shell, placeholder dashboard with `TEST MODE` banner, ESLint, Prettier, Vitest tests.
   - `frontend/customer-tracking` (Vite + React + TS strict): minimal scaffold with `/track/:token` placeholder, `TEST MODE` banner, ESLint, Prettier, Vitest smoke test.
   - Shared neutral CSS design tokens (`frontend/design-tokens/tokens.css`) and OpenAPI-generated TypeScript types only; zero shared runtime logic or client-trusted role checks.
5. **Infrastructure & CI**:
   - `infrastructure/docker/docker-compose.yml` (local PostgreSQL + PostGIS bound strictly to `127.0.0.1`) and multi-stage Dockerfiles for backend and all three frontend apps.
   - Updated `.github/workflows/ci.yml` executing backend Spotless/Checkstyle/ArchUnit/unit/Testcontainers tests, all three frontend lint/format/typecheck/test/build pipelines, and a dependency vulnerability scan.

## Verification Criteria

- Backend: `./mvnw spotless:check checkstyle:check verify` passes on Java 21 (including ArchUnit, auth/RBAC/redaction/TOTP unit tests, and Testcontainers PostGIS integration tests proving 401 unauthenticated, 403 unauthorised role, MFA login, refresh rotation, lockout, rate limit, and audit logging).
- Frontends: `npm run format:check`, `npm run lint`, `npm run typecheck`, `npm test`, and `npm run build` pass independently in all three apps.
- Docs: `README.md`, `docs/architecture.md`, `docs/adr/0005`–`0006`, `docs/assumptions.md`, and `CHANGELOG.md` updated cleanly.
