# ADR-0008: Technician Presence State Machine, Browser GPS Ingestion & Private Document Storage

- **Status**: Accepted
- **Date**: 2026-12-10
- **Phase**: Phase 3 (Technician Portal & Presence/Location)

## Context

QuickFix V2.0 uses a mobile-first responsive Technician Portal (optional PWA) as the sole source of technician online presence and browser GPS location (`FD-05`, `FD-06`). Because browser Geolocation (`watchPosition`) cannot guarantee uninterrupted background updates when a tab is closed or suspended, the system must separate current presence state from append-only GPS snapshot history, validate every location update server-side, mark stale sessions honestly, purge old raw coordinates on a retention schedule, and store KYC/skill documents privately outside PostgreSQL.

## Decisions

1. **One-Way Module Dependency DAG (Zero Circular Coupling)**:
   - `configpolicy` owns `tracking_presence_policy_configs` (versioned, effective-dated intervals, staleness threshold, session expiry, retention days, agreement version) and exposes `OperationalPolicyLookupService`.
   - `technician` owns `technicians`, `technician_skills`, `technician_service_areas`, `technician_terms_acceptances`, `technician_documents`, and `technician_support_tickets`; exposes `TechnicianEligibilityService`.
   - `presence` owns `technician_presence` (current online session, Appendix A.1 presence state, Appendix A.2 location state, latest PostGIS point) and calls `TechnicianEligibilityService` + `OperationalPolicyLookupService`. When an online handshake includes the required first valid GPS point, `presence` publishes `TechnicianOnlineLocationEvent` in `com.quickfix.shared.events`.
   - `tracking` owns append-only `technician_location_snapshots` (`GEOGRAPHY(POINT, 4326)` with GiST index `technician_location_gix` and `(technician_id, recorded_at DESC)` index), consumes `TechnicianOnlineLocationEvent`, validates/throttles/rate-limits `POST /api/technician/me/location`, updates current position via `PresenceStateService`, and runs the scheduled raw-snapshot retention purge job.
2. **Server-Side Presence & Location Guards**:
   - Going online requires `verification_status = APPROVED`, `active_status = TRUE`, acceptance of the currently configured `agreement_version`, and a valid initial GPS fix (no null-island `(0,0)`, valid bounds, acceptable accuracy, fresh timestamp).
   - Every location update verifies the signed-in `AuthenticatedPrincipal`, active non-expired session, and `location_sharing_enabled = true`; updates after `OFFLINE` or expiry fail with `409`.
   - Duplicate/rapid updates (`< min_update_interval_seconds`) and tiny movements (`< min_movement_meters` within the waiting heartbeat window) refresh `last_seen_at` without bloating append-only snapshots.
   - A scheduled job marks technicians `LOCATION_STALE` / `STALE` once `now - latest_location_at > stale_threshold_seconds` (seeded `45s`) and expires sessions past `online_until` (seeded `120 min`).
3. **Private Object Storage Adapter (`PrivateObjectStorage`)**:
   - Introduced `com.quickfix.shared.storage.PrivateObjectStorage` with a `LocalFilesystemObjectStorage` development implementation and strict MIME + magic-byte validation (`JPEG`, `PNG`, `WEBP`, `PDF`), configurable max file size (`5 MB`), SHA-256 digesting, opaque UUID object keys, and path-traversal protection.
   - PostgreSQL stores only protected metadata references in `technician_documents`. Every admin download emits an `ADMIN_DOCUMENT_ACCESSED` entry in `audit_logs`.
4. **No Tokens in `localStorage` & Honest Mobile UX**:
   - `frontend/technician-portal` continues using backend `HttpOnly` cookies exclusively; `localStorage` is never used for tokens.
   - Browser Geolocation is requested only after an explicit click in the **GO ONLINE** flow; `GO OFFLINE` clears the watch immediately; network outages retry with backoff and never report `LIVE` status while failing.

## Consequences

- ArchUnit module isolation remains strictly enforced (`tracking -> presence.api -> technician.api -> configpolicy.api / catalogue.api / identity.api`).
- Swapping `LocalFilesystemObjectStorage` for S3/MinIO in production requires adding one adapter bean implementing `PrivateObjectStorage` with zero changes to `technician` domain logic.
- All tracking intervals, staleness windows, session durations, retention days, and agreement versions remain 100% admin-configurable without code deployments.
