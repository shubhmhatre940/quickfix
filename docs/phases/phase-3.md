# Phase 3 Plan — Technician Portal, Presence & Live Location Ingestion

- **Branch**: `phase/3-technician-portal` (branched from `main`)
- **Date**: 2026-12-10
- **Plan Reference**: Plan V2.0 Sections 3.2, 3.3, 4, 11, 12.1, 13.3, 16.1, Appendix A.1–A.2
- **Governance Inputs**: [`docs/ENGINEERING_RULES.md`](../ENGINEERING_RULES.md), [`docs/decision-register.md`](../decision-register.md) (`FD-03`, `FD-05`, `FD-06`, `FD-07`, `FD-13`, `FD-15`), [`docs/go-live-blockers.md`](../go-live-blockers.md) (`GB-02`, `GB-03`)
- **Scope Boundary**: Technician portal, onboarding/verification, presence state machine, browser GPS ingestion, stale detection, location retention, and private document storage only — **no WhatsApp, dispatch, or payments yet**.

## Deliverables

1. **Architecture & Field-Testing Docs**:
   - `docs/adr/0008-technician-presence-location-and-private-storage.md`
   - `docs/field-testing.md` (manual Android / mobile browser GPS & network field-testing checklist)
2. **Database Schema & Local/Test Seed (`database/`)**:
   - `database/migrations/V3__technician_presence_tracking.sql`: `tracking_presence_policy_configs`, `technicians`, `technician_skills`, `technician_service_areas`, `technician_terms_acceptances`, `technician_documents`, `technician_presence`, `technician_location_snapshots` (PostGIS `GEOGRAPHY(POINT, 4326)`, GiST index `technician_location_gix`, latest index `technician_location_latest_idx`), and `technician_support_tickets`.
   - `database/seed/R__phase3_seed_data.sql` (local & test profiles only): seeds `tracking_presence_policy_configs` with binding founder defaults (`PORTAL_ONLY`, `30s` waiting, `10s` en route, `45s` stale threshold, `120 min` online session, `30d` raw snapshot retention, placeholder agreement version).
3. **Backend Modules (`backend/spring-boot`)**:
   - `com.quickfix.shared.storage`: `PrivateObjectStorage` interface + `LocalFilesystemObjectStorage` adapter enforcing MIME allowlist, magic-byte validation, file size cap, SHA-256 hashing, and path-traversal prevention.
   - `com.quickfix.configpolicy`: versioned `tracking_presence_policy_configs` management & `OperationalPolicyLookupService.resolveTrackingPresencePolicy(Instant)`.
   - `com.quickfix.technician`: technician onboarding, profile/skills/service-area management, versioned terms acceptance, private KYC/skill document upload, support tickets, and Admin verification workflow (`PENDING`, `APPROVED`, `REJECTED`, `SUSPENDED`) + audited document download.
   - `com.quickfix.presence`: Appendix A.1 presence state machine (`OFFLINE`, `LOGIN_PENDING`, `WAITING_FOR_LOCATION`, `AVAILABLE`, `BUSY`, `PAUSED`, `LOCATION_STALE`, `SUSPENDED`), configurable online session expiry & renewal (default 2 hours), eligibility gating (`APPROVED` + `ACTIVE` + accepted terms + first valid location), and scheduled stale/expiry maintenance job.
   - `com.quickfix.tracking`: authenticated GPS ingestion (`POST /api/technician/me/location`), rate limiting, coordinate/accuracy/timestamp validation, duplicate & tiny-movement throttling, rejection when `OFFLINE`, PostGIS append-only snapshot persistence separate from latest position, and scheduled retention cleanup job.
4. **Frontends**:
   - `frontend/technician-portal`: mobile-first installable PWA (`manifest.webmanifest` + static-shell `sw.js`), EN/HI/MR i18n layer, all Section 4.2 screens (Login, Dashboard, Profile & Skills, Location Sharing, Offers & Jobs placeholder, Earnings & Weekly Dues placeholder, Support), consent-gated `navigator.geolocation.watchPosition`, persistent `LOCATION SHARING ON` banner, honest error/stale/retry handling, zero tokens in `localStorage`.
   - `frontend/admin-dashboard`: Technician Verification & Document Review screen (`/technicians`) with audited document viewing and honest presence/location stale indicators.
5. **Automated Verification**:
   - Backend unit tests (state transitions, location validation/throttling, stale marking, retention, private storage validation) and Testcontainers PostGIS integration tests (`Phase3TechnicianPortalIT`).
   - Frontend Vitest component tests with mocked `navigator.geolocation` for Technician Portal and Admin technician review tests.
