# Phase 5 Plan — Dispatch Engine & Live Tracking

**Branch**: `phase/5-dispatch-tracking`  
**Plan References**: Sections 4.3, 4.4, 6, 12.1–12.3, 14, Appendix A  
**Binding Decisions**: [`docs/decision-register.md`](../decision-register.md) (`FD-01`–`FD-19`) & [`docs/go-live-blockers.md`](../go-live-blockers.md) (`GB-01`–`GB-06`)

---

## Goal

Build production-quality hyperlocal dispatch and consent-based live tracking across the existing Spring Boot modular monolith and three separate React/TypeScript frontends, tested end-to-end via the `WhatsAppProvider` / `FakeWhatsAppProvider` interface without requiring live Meta WhatsApp delivery (`GB-05`).

## Scope & Architecture

### 1. Database & Configuration (`V6__dispatch_and_live_tracking.sql`)
- Add `allow_offers_without_fresh_gps` (`BOOLEAN DEFAULT FALSE`) to `dispatch_policy_configs` (`FD-18`).
- Extend `service_requests` with dispatch/assignment lifecycle fields (`assigned_technician_id`, `assigned_at`, `en_route_at`, `arrived_at`, `dispatch_started_at`, `current_wave`, `reassignment_count`, `no_technician_at`, `dispatch_policy_id`, `dispatch_policy_version`) and allow `DISPATCHING` and `REASSIGNING` in status constraint.
- Extend `technicians` with optional `base_location GEOGRAPHY(POINT, 4326)` (low-confidence tie-breaker only, never live), reliability/fairness counters (`completed_jobs_count`, `cancelled_jobs_count`, `rating_avg_x100`, `last_offered_at`, `last_assigned_at`, `reliability_review_required`, `reliability_review_flagged_at`), and `technician_cancellations` history table.
- Create `dispatch_rounds`, `technician_offers`, and `customer_tracking_tokens` (storing SHA-256 token hashes only) with indexes for `FOR UPDATE SKIP LOCKED` wave processing and offer lookup.
- Update `database/roles.sql` to deny `quickfix_readonly` access to `customer_tracking_tokens`.

### 2. Backend Modules (Strict ArchUnit `.api` Boundaries)
- **`booking`**: Full validated Phase 5 `BookingStateMachine` (`CREATED`, `DISPATCHING`, `OFFERED`, `ASSIGNED`, `EN_ROUTE`, `ARRIVED`, `NO_TECHNICIAN`, `REASSIGNING`, `CANCELLED`), `BookingDispatchPort` with single conditional UPDATE atomic assignment, and `BookingCreatedEvent` / `BookingCancelledEvent` publication. No Phase 6 quote/OTP/STARTED/COMPLETED logic.
- **`configpolicy`**: Expose `allowOffersWithoutFreshGps` on `DispatchPolicyView` and `CreateDispatchPolicyRequest`.
- **`presence`**: PostGIS `ST_DWithin` / `ST_Distance` fresh-GPS candidate query using `technician_presence_location_gix`, `BUSY` / `AVAILABLE` job transitions, automatic `EN_ROUTE` (10s) / `ARRIVED` / `WAITING` (30s) location mode switching, and `TechnicianLocationUpdatedEvent` broadcasting on location/stale changes.
- **`technician`**: `TechnicianDispatchLookupService` returning verified skills, coverage, optional base coordinates, fairness timestamps, and post-acceptance cancellation tracking (3 cancellations in 7 days opens an admin review).
- **`dispatch`**:
  - Pluggable `TechnicianEligibilityEvaluator` (9 explicit rules, 1 unit test each) and `TechnicianRankingStrategy` (fresh PostGIS distance -> low-confidence base tie-breaker only when policy permits -> reliability -> fair rotation).
  - Operating-hours gate (`09:00–21:00 IST` configurable), cancelled-booking guard, progressive wave worker (`FOR UPDATE SKIP LOCKED`, survives restarts, initiates within 5s).
  - Atomic single-winner acceptance closing losing offers, releasing full address/contact to the winner only, transitioning presence to `BUSY`, and triggering signed tracking link creation.
  - Failure & reassignment (`NO_TECHNICIAN` fallback with customer `"retry"`, admin alert queue, manual assignment with mandatory reason + audit log, never re-notifying declined/expired/cancelled technicians).
  - Technician endpoints (`/api/technician/me/offers`, `/api/offers/{id}/accept`, `/api/offers/{id}/decline`, `/api/technician/me/jobs`, `/api/jobs/{id}/status`, `/api/jobs/{id}/cancel`) and Admin endpoints (`/api/admin/dispatch/requests`, `/api/admin/dispatch/alerts/no-technician`, `/api/admin/requests/{id}/assign`, `/api/admin/requests/{id}/retry-dispatch`).
- **`tracking`**:
  - Signed, unguessable, single-booking `customer_tracking_tokens` (HMAC-SHA256 + SHA-256 hash persistence, TTL configurable via `TRACKING_TOKEN_TTL_MINUTES`, link built from `TRACKING_BASE_URL`, revoked on cancel/complete/reassign, denied on expiry or cross-booking).
  - Public token-protected tracking API (`GET /api/public/track/{token}` and `GET /track/{token}`) returning first name, service, booking status, honest `LIVE`/`DEGRADED`/`STALE`/`OFFLINE`/`UNAVAILABLE` status, founder EN/HI/MR copy (`FD-19`), and conservative ETA range ONLY when `LIVE` and reliable.
  - Admin Live Operations Map API (`GET /api/admin/live-map`, audit-logged).
  - STOMP WebSocket (`/ws`) topics `/topic/admin/live-operations` (admin role authorised on subscribe) and `/topic/booking/{id}/technician-location` (booking-scoped token authorised on subscribe), with unauthorised subscribe rejection + audit logging.
- **`whatsapp`**: `WhatsAppNotificationService` queueing localized EN/HI/MR alerts via existing outbox (respecting 24h window & templates), handling technician WhatsApp accept/decline against the same offer record, and handling customer `"retry"` on `NO_TECHNICIAN`.
- **Local/Test-Only Dev Tools (`@Profile({"local", "test"})`)**:
  - Endpoint & helper to seed 6 synthetic approved online technicians around Azad Nagar, Andheri West (`19.1330, 72.8295`).
  - Admin-only local outbox viewer (`GET /api/admin/dev/outbox`) with masked phone numbers.
  - PowerShell GPS movement simulator `scripts/simulate-technician-movement.ps1`.
  - Automated test proving dev endpoints/seeders are completely absent in `staging` and `production`.

### 3. Frontends (EN / HI / MR, Accessible, Mobile-First, Configurable Map Tiles)
- **`frontend/admin-dashboard`**: Live Operations Map (Leaflet + STOMP auto-reconnect) showing online technicians (`LIVE`/`DEGRADED`/`STALE`/`OFFLINE`), open requests, wave status, last-update timestamps, request detail + offer history, manual assignment with mandatory reason, `NO_TECHNICIAN` alert queue, and `allowOffersWithoutFreshGps` setting on Dispatch Settings.
- **`frontend/technician-portal`**: Production Offers & Jobs screen (EN/HI/MR) with live offer countdown timers, accept/decline, post-acceptance job detail, Google Maps navigation link, `EN_ROUTE` & `ARRIVED` status actions, and cancel assignment.
- **`frontend/customer-tracking`**: Production mobile-first Live Tracking page at `/track/:token` (EN/HI/MR) with Leaflet map + attribution, STOMP auto-reconnect, honest `LIVE`/`DEGRADED`/`STALE`/`OFFLINE`/`UNAVAILABLE` messaging, and reliable-only ETA range.

### 4. Verification & Documentation
- Unit, PostGIS Testcontainers integration, concurrency, restart-recovery, WebSocket auth, token security, profile isolation, and `EXPLAIN` performance tests (`< 500 ms` p95 documented in `docs/performance.md`).
- Frontend Vitest component tests for offers, admin map statuses, and customer tracking page.
- Update `docs/architecture.md`, `docs/assumptions.md`, `docs/field-testing.md`, `README.md`, `CHANGELOG.md`, OpenAPI contract, and generated frontend TypeScript types.
- Run Spotless, Checkstyle, `mvnw clean verify` (JDK 21), all three frontend checks, and local Trivy + `npm audit` scans before pushing `phase/5-dispatch-tracking`.
