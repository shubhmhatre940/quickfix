# ADR 0010: Dispatch Engine, Atomic First-Valid Acceptance, Signed Tracking Tokens & Real-Time WebSockets

- **Status**: Accepted
- **Date**: 2026-12-22
- **Phase**: Phase 5 (Dispatch Engine & Live Tracking)

---

## Context

Phase 5 introduces hyperlocal dispatch and real-time live tracking while preserving strict modular-monolith boundaries (ArchUnit), multi-instance worker safety, zero double-assignments under concurrent technician acceptances, and privacy-preserving customer visibility.

Key requirements and constraints:
1. Eligible technician matching must run under 500 ms p95 at pilot scale using PostgreSQL + PostGIS and must never treat stale or missing GPS as live (`FD-18`).
2. Pending dispatch rounds and offer deadlines must survive backend restarts and remain safe when multiple backend instances run concurrently.
3. Simultaneous technician acceptances must guarantee exactly one assigned technician per request with zero race conditions (Plan V2.0 §6.4).
4. Customers must see only their assigned technician via a short-lived, unguessable, booking-scoped tracking link that is immediately invalidated on cancellation, reassignment, completion, or expiry (Plan V2.0 §§4.5, 12.3, 13.3).
5. Real-time WebSocket subscriptions (`/topic/admin/live-operations` and `/topic/booking/{id}/technician-location`) must enforce backend authorisation on `SUBSCRIBE` and log rejected attempts.
6. Local development and CI must run without live Meta WhatsApp delivery (`GB-05`) and default map tiles must remain environment-configurable (`GB-06`).

---

## Decision

1. **Module Communication via `.api` Ports & Domain Events**:
   - `dispatch` never imports `booking`, `presence`, `technician`, `tracking`, or `whatsapp` repositories. Instead, it depends strictly on `BookingDispatchPort`, `PresenceStateService`, `TechnicianDispatchLookupService`, `CustomerTrackingService`, `OperationalPolicyLookupService`, and `WhatsAppNotificationService`.
   - PostGIS `ST_DWithin` / `ST_Distance` candidate filtering runs inside `presence`'s `TechnicianPresenceRepository` against the existing GIST index `technician_presence_location_gix` (`GEOGRAPHY(POINT, 4326)`).

2. **Pluggable Eligibility & Ranking Interfaces**:
   - `TechnicianEligibilityEvaluator` enforces all 9 Section 6.1 criteria independently, reading `allow_offers_without_fresh_gps` (default `false`, `FD-18`) from versioned `dispatch_policy_configs`.
   - `TechnicianRankingStrategy` ranks fresh-GPS technicians by PostGIS distance first, allows registered `base_location` only as a low-confidence tie-breaker when policy explicitly permits non-fresh-GPS offers (never labelled `LIVE`), and breaks comparable-distance ties via reliability (recent cancellations, rating, review status) and fair rotation (`last_offered_at`, `last_assigned_at`).

3. **Multi-Instance Safe Wave Engine (`FOR UPDATE SKIP LOCKED`)**:
   - Every dispatch wave (`dispatch_rounds`) and individual offer (`technician_offers`) is persisted with explicit `expires_at` timestamps.
   - Scheduled workers claim due `CREATED` requests (inside configured operating hours only) and expired `ACTIVE` rounds using PostgreSQL `SELECT ... FOR UPDATE SKIP LOCKED` so concurrent instances never double-dispatch or double-expire waves.

4. **Single Conditional `UPDATE` Atomic Acceptance**:
   - Offer acceptance executes in a single transaction that locks the offer row (`FOR UPDATE`), verifies ownership, `PENDING` state, expiry, and no incompatible active job, then runs a single conditional SQL update on `service_requests`:
     `WHERE id = :requestId AND status IN ('DISPATCHING', 'OFFERED', 'REASSIGNING') AND assigned_technician_id IS NULL`.
   - Only the transaction whose update affects `1` row wins (`ACCEPTED`, technician `BUSY`, losing offers marked `LOST`, tracking token issued); all concurrent callers observe `0` updated rows, mark their offer `LOST`, and receive `409 OFFER_ALREADY_TAKEN`.

5. **HMAC-SHA256 Signed Single-Booking Tracking Tokens (Hashed at Rest)**:
   - Tracking tokens carry `(tokenId, bookingId, exp, nonce)` signed with `TRACKING_TOKEN_SECRET` (HMAC-SHA256).
   - PostgreSQL stores only `SHA-256(token)` in `customer_tracking_tokens` (inaccessible to `quickfix_readonly`), enabling immediate server-side revocation on booking cancellation, reassignment, or completion without storing raw bearer secrets.

6. **STOMP WebSocket Subscribe Authorisation**:
   - Spring WebSocket + STOMP exposes `/ws` with an inbound `ChannelInterceptor` validating admin session cookies (`SUPER_ADMIN` / `OPERATIONS_ADMIN`) for `/topic/admin/live-operations` and single-booking tracking tokens (`X-Tracking-Token` header or handshake query token) for `/topic/booking/{bookingId}/technician-location`.
   - Any unauthorised `SUBSCRIBE` is rejected with `AccessDeniedException` and recorded in `audit_logs`.

7. **Configurable Map Tiles & Local Dev Simulation**:
   - Frontends use Leaflet with `VITE_MAP_TILE_URL`, `VITE_MAP_ATTRIBUTION`, and optional `VITE_MAP_TILE_API_KEY` (defaulting to OpenStreetMap dev tiles locally with visible attribution; production tile provider tracked in `GB-06`).
   - Synthetic 6-technician pilot seeding and masked outbox inspection endpoints are guarded by `@Profile({"local", "test"})` and verified absent in `staging`/`production`.

---

## Consequences

- **Positive**: Zero double-assignments under concurrency, crash-safe wave progression, deterministic ArchUnit isolation, instant token revocation, and full end-to-end testability without live Meta WhatsApp credentials.
- **Trade-offs**: In-memory Spring simple STOMP broker serves single-node pilot scale cleanly; horizontal multi-node WebSocket fan-out in later scale-out phases will swap the simple broker for a relay broker (e.g., RabbitMQ/Redis pub-sub) without changing topic names or authorisation contracts.
