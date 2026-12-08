# Changelog

All notable changes to QuickFix are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and commits follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/).

## [Unreleased]

### Added — Phase 1 (Repository & Security Foundation)
- **Backend (`backend/spring-boot`)**: Scaffolded Java 21 + Spring Boot `3.4.5` modular monolith with committed Apache Maven Wrapper (`mvnw`/`mvnw.cmd`), Spotless (Palantir Java Format), Checkstyle, ArchUnit architecture tests (`ModularArchitectureTest`), fail-fast `@Validated` env configuration across `local`, `test`, `staging`, and `production` profiles, Actuator health/liveness/readiness probes, correlation IDs, structured JSON logging with PII/UPI/GPS/credential redaction (`SensitiveDataRedactor`), global exception handling, and OpenAPI 3.1 contract export (`docs/api-contracts/openapi.json`).
- **Database (`database/`)**: Added Flyway `V1__foundation_schema.sql` (`postgis`, `pgcrypto`, `roles`, `users`, `technician_credentials`, `auth_sessions`, `audit_logs`, `platform_runtime_flags`; UUID keys, `TIMESTAMPTZ`, zero float money) and `database/roles.sql` + `database/README.md` provisioning least-privilege `quickfix_migrator`, `quickfix_app` (append-only `audit_logs`), `quickfix_readonly` (credentials excluded), and `quickfix_backup` roles, verified against PostGIS Testcontainers (`DatabaseRolesIT`).
- **Authentication, RBAC & Audit**: Implemented Argon2id password hashing, Admin RFC 6238 TOTP MFA (AES-256-GCM encrypted secrets), separate Admin (`/api/admin/**`) and Technician (`/api/technician/**`) channel-isolated `HttpOnly` `SameSite` cookies, short-lived JWT access tokens + rotating SHA-256 refresh sessions with token-family reuse detection, account lockout after repeated failures, sliding-window login rate limiting (`429 Retry-After`), Cookie CSRF (`XSRF-TOKEN` / `X-XSRF-TOKEN`), restricted CORS, security headers, deny-by-default method-level RBAC across all 6 roles, and append-only `AuditService`.
- **Separate Frontends (`frontend/`)**: Scaffolded independent Vite + React 19 + TypeScript strict applications for `admin-dashboard` (MFA login, backend-verified protected shell, placeholder dashboard), `technician-portal` (mobile-first phone login, backend-verified shell, placeholder dashboard), and `customer-tracking` (minimal `/track/:token` scaffold), sharing only `frontend/design-tokens/tokens.css` and `openapi-typescript` generated types, all showing `TEST MODE` / `PLACEHOLDER` banners and passing Prettier, ESLint, TypeScript strict, Vitest, and Vite production builds with 0 npm audit vulnerabilities.
- **Infrastructure & CI**: Added loopback-only PostgreSQL + PostGIS `infrastructure/docker/docker-compose.yml`, multi-stage non-root Dockerfiles for all 4 apps, and upgraded `.github/workflows/ci.yml` with Java 21 + Testcontainers verification, all 3 frontend build/lint/test jobs, and Trivy + `npm audit` dependency vulnerability scanning.
- **Documentation & ADRs**: Added `docs/phases/phase-1.md`, `docs/adr/0005-maven-and-vite-build-tooling.md`, and `docs/adr/0006-cookie-session-jwt-mfa-and-rbac-auth.md`, and updated `README.md`, `docs/architecture.md`, and `docs/assumptions.md`.

### Added — Phase 0 (Binding Founder Decisions & Monorepo Init)
- Recorded all 16 binding Phase 0 founder decisions in `docs/decision-register.md` (status `CONFIRMED`, 2026-12-08), including verified Azad Nagar, Andheri West, Mumbai PIN code (`400053`), `Asia/Kolkata` operating hours (`09:00–21:00 IST`), `EN/HI/MR` languages, starting services, portal-only GPS intervals (`10s`/`30s`/`45s`), `12%` commission default (`5%–25%` bounds, labour-only), dense-urban dispatch defaults (`0–1/1–2/2–3/max 5 km`, `15s`), weekly cycle + `3-day` grace + admin-reviewed undisputed pause, UTR-only UPI proof, 4 admin roles, disabled-by-default cancellation fees, and Meta sandbox tunnel dev workflow.
- Added `docs/go-live-blockers.md` tracking all four `NOT YET AVAILABLE` pre-pilot blockers (company bank/UPI, domain, CA/lawyer legal agreements, Meta Business verification) and mandatory `TEST MODE` / `PLACEHOLDER` labelling rules.
- Added `docs/phases/phase-0.md` documenting the Phase 0 decision-capture execution plan.
- Initialised `quickfix` monorepo directory structure matching V2.0 Plan Section 10.2 (`backend/spring-boot` with 17 domain modules, separate `frontend/technician-portal`, `frontend/admin-dashboard`, and `frontend/customer-tracking` apps, `database/migrations`, `database/seed`, `docs`, and `infrastructure`).
- Added repository baseline configuration (`.gitignore`, `.gitattributes`, `.editorconfig`, `LICENSE` placeholder, root `README.md`, and placeholder `.env.example` templates).
- Added engineering governance and architecture documentation (`docs/ENGINEERING_RULES.md`, `docs/architecture.md`, `docs/assumptions.md`, `docs/SRS.md`, initial ADRs in `docs/adr/`, and phase roadmap index in `docs/phases/`).
- Added GitHub Actions CI skeleton (`.github/workflows/ci.yml`) with repository hygiene checks and Phase 1+ build/lint/test hooks for backend, frontends, and Flyway migrations.

### Changed
- Updated `docs/ENGINEERING_RULES.md` to require every phase to read `docs/decision-register.md` first, prohibit hardcoding any decision value, require every value to be admin-configurable and seeded as default, and enforce `docs/go-live-blockers.md` pre-pilot guardrails.
- Updated `docs/SRS.md`, `docs/architecture.md`, `docs/assumptions.md`, and `README.md` to align with all binding Phase 0 founder decisions and supersede conflicting Plan V2.0 planning examples.
