# Changelog

All notable changes to QuickFix are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and commits follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/).

## [Unreleased]

### Added
- Initialised `quickfix` monorepo directory structure matching V2.0 Plan Section 10.2 (`backend/spring-boot` with 17 domain modules, separate `frontend/technician-portal`, `frontend/admin-dashboard`, and `frontend/customer-tracking` apps, `database/migrations`, `database/seed`, `docs`, and `infrastructure`).
- Added repository baseline configuration (`.gitignore`, `.gitattributes`, `.editorconfig`, `LICENSE` placeholder, root `README.md`, and placeholder `.env.example` templates).
- Added engineering governance and architecture documentation (`docs/ENGINEERING_RULES.md`, `docs/architecture.md`, `docs/assumptions.md`, `docs/SRS.md`, initial ADRs in `docs/adr/`, and phase roadmap index in `docs/phases/`).
- Added GitHub Actions CI skeleton (`.github/workflows/ci.yml`) with repository hygiene checks and Phase 1+ build/lint/test hooks for backend, frontends, and Flyway migrations.
