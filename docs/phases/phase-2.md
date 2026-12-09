# Phase 2 Plan — Dynamic Admin Configuration

- **Branch**: `phase/2-admin-config` (branched from `main`)
- **Date**: 2026-12-09
- **Plan Reference**: Plan V2.0 Sections 2, 5, 9, 11, 12.2, 15.1
- **Governance Inputs**: [`docs/ENGINEERING_RULES.md`](../ENGINEERING_RULES.md), [`docs/decision-register.md`](../decision-register.md), [`docs/go-live-blockers.md`](../go-live-blockers.md), [`docs/seed/phase-2-seed-data.md`](../seed/phase-2-seed-data.md)
- **Rule**: Nothing commercial is hardcoded. Every value from `docs/decision-register.md` and `docs/seed/phase-2-seed-data.md` is stored as versioned, effective-dated, admin-configurable rows seeded as defaults.

## Deliverables

1. **Documentation & Seed Specification**:
   - `docs/seed/phase-2-seed-data.md` storing the exact founder-provided categories, sub-services, 48 issue types (EN/HI/MR), placeholder visit fees, commission bounds, cancellation defaults, dispatch defaults, and placeholder warranty rules.
   - `docs/adr/0007-versioned-config-and-catalogue-caching.md`.
2. **Database Migrations (`database/`)**:
   - `database/migrations/V2__admin_dynamic_configuration.sql`: `service_areas`, `service_categories`, `services`, `service_issue_types`, `localised_labels` (with `translation_review_status`: `NEEDS_REVIEW` / `REVIEWED`), `service_fee_configs`, `commission_rules`, `cancellation_policies`, `dispatch_policy_configs`, `warranty_policy_configs`, `weekly_remittance_policy_configs`. UUID PKs, `TIMESTAMPTZ`, integer paise, basis points, strict CHECK constraints.
   - `database/seed/R__phase2_seed_data.sql`: Idempotent Flyway repeatable migration loaded **only** in `local` and `test` profiles (`classpath:db/seed`), seeding Azad Nagar (`400053`, `Asia/Kolkata`), 3 categories, 15 sub-services, 48 issue types (all HI/MR marked `NEEDS_REVIEW`), placeholder visit fees in paise, 12% global commission (`5%`–`25%` bounds), disabled-by-default cancellation policies, dense-urban dispatch settings, placeholder 7-day warranty, and weekly remittance policy.
3. **Backend Modules (`backend/spring-boot`)**:
   - `com.quickfix.catalogue`: Dynamic categories, services, issue types, service areas, translation review status updates, soft-deactivation protecting history-referenced services, and short-lived cached active bot read API (`BotCatalogueService` + `GET /api/public/catalog/active`) invalidated immediately on admin save.
   - `com.quickfix.pricing`: Append-only effective-dated `service_fee_configs`, `commission_rules` (`GLOBAL`, `CATEGORY`, `SERVICE`, `TECHNICIAN`, `TECHNICIAN_SERVICE` precedence + bounds validation), `cancellation_policies` (4 actor types), optional second-approver workflow, mandatory change reason, audit logging, and `CommercialPolicyResolver` returning exact resolved policies + version IDs for booking snapshots.
   - `com.quickfix.configpolicy`: Append-only effective-dated `dispatch_policy_configs`, `warranty_policy_configs`, and `weekly_remittance_policy_configs` with mandatory change reasons, audit logs, and optional second-approver support.
   - Security audit hook: every `403 ACCESS_DENIED` on `/api/admin/**` writes a `SECURITY_ACCESS_DENIED` entry to `audit_logs` via decoupled Spring event listener.
4. **Admin Dashboard (`frontend/admin-dashboard`)**:
   - Interactive, accessible screens for Service Catalogue (with `NEEDS REVIEW` translation badges + bot preview), Pricing & Visit Fees (`PLACEHOLDER / TEST MODE` badges), Commission & Policy (including Warranty & Weekly Remittance tabs), Cancellation Rules (4 actor types), and Dispatch Settings — each showing version number, last updated by, effective dates, mandatory change reason, preview before publishing, validation errors, and loading/empty/error states.
   - OpenAPI 3.1 contract regenerated in `docs/api-contracts/openapi.json` and frontend TypeScript types regenerated via `openapi-typescript`.
5. **Automated Verification**:
   - Unit tests for every commission precedence level, area vs. default visit fee precedence, cancellation precedence, effective-date boundaries, and bounds validation.
   - Testcontainers PostGIS integration tests proving future rate changes never alter existing snapshots, unauthorised roles get `403` and are written to `audit_logs`, hard-delete of history-referenced services is blocked, and catalogue cache invalidates immediately on admin save.
   - Frontend Vitest tests, ESLint, Prettier, TypeScript strict check, and Vite build.
