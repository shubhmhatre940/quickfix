# Changelog

All notable changes to QuickFix are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and commits follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/).

## [Unreleased]

### Added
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
