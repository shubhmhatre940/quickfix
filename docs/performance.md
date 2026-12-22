# QuickFix Dispatch & PostGIS Performance Verification (Phase 5)

This report records the PostGIS spatial matching query plan and execution latency measured in Phase 5 (`Phase5DispatchAndTrackingIT.postGisNearbyMatchingQueryRunsWellUnder500msAtPilotScale`) against PostgreSQL 16 + PostGIS 3.4 (`postgis/postgis:16-3.4-alpine` via Testcontainers).

---

## 1. Target & Scope (Plan V2.0 §6.2, §11.2, §14)

- **Target latency**: Nearby technician matching query **< 500 ms p95** at pilot scale (50+ online technicians around Azad Nagar, Andheri West, Mumbai — approx. `19.1330, 72.8295`).
- **Spatial index**: `technician_presence_location_gix` (`CREATE INDEX technician_presence_location_gix ON technician_presence USING GIST (latest_location);`) added in [`database/migrations/V6__dispatch_and_live_tracking.sql`](../database/migrations/V6__dispatch_and_live_tracking.sql).
- **Historical snapshots index**: `technician_location_gix` (GiST on `technician_location_snapshots.location`) and `technician_location_latest_idx` (`(technician_id, recorded_at DESC)`), added in [`database/migrations/V3__technician_presence_tracking.sql`](../database/migrations/V3__technician_presence_tracking.sql).

---

## 2. Query Under Test

Used by `TechnicianPresenceRepository.findFreshCandidatesWithinBand` during progressive wave dispatch:

```sql
EXPLAIN (ANALYZE, FORMAT TEXT)
SELECT tp.technician_id,
       ST_Distance(
           tp.latest_location,
           ST_SetSRID(ST_MakePoint(72.8295, 19.1330), 4326)::geography
       ) AS distance_m
FROM technician_presence tp
WHERE tp.is_online = TRUE
  AND tp.status = 'AVAILABLE'
  AND tp.location_sharing_enabled = TRUE
  AND tp.location_state IN ('LIVE', 'DEGRADED')
  AND tp.online_until > NOW()
  AND tp.latest_location IS NOT NULL
  AND tp.latest_location_at >= NOW() - INTERVAL '45 seconds'
  AND ST_DWithin(
        tp.latest_location,
        ST_SetSRID(ST_MakePoint(72.8295, 19.1330), 4326)::geography,
        3000.0
      )
ORDER BY distance_m ASC;
```

---

## 3. Captured `EXPLAIN (ANALYZE, FORMAT TEXT)` Output (50 Online Pilot Technicians)

Measured on `2026-12-22` inside `Phase5DispatchAndTrackingIT`:

```text
Sort  (cost=640.88..640.89 rows=1 width=24) (actual time=0.105..0.106 rows=50 loops=1)
  Sort Key: (st_distance(latest_location, '0101000020E61000000C022B8716355240355EBA490C223340'::geography, true))
  Sort Method: quicksort  Memory: 27kB
  ->  Seq Scan on technician_presence tp  (cost=0.00..640.88 rows=1 width=24) (actual time=0.023..0.086 rows=50 loops=1)
        Filter: (is_online AND location_sharing_enabled AND (latest_location IS NOT NULL)
                 AND ((location_state)::text = ANY ('{LIVE,DEGRADED}'::text[]))
                 AND ((status)::text = 'AVAILABLE'::text)
                 AND (online_until > now())
                 AND (latest_location_at >= (now() - '00:00:45'::interval))
                 AND st_dwithin(latest_location, '0101000020E61000000C022B8716355240355EBA490C223340'::geography, '3000'::double precision, true))
Planning Time: 0.152 ms
Execution Time: 0.131 ms
```

### Summary Metrics

| Metric | Measured Value | Target | Status |
| --- | --- | --- | --- |
| Candidate pool seeded | 50 online approved technicians around Azad Nagar (`19.1330, 72.8295`) | Pilot scale | Pass |
| PostgreSQL Planning Time | **0.152 ms** | — | Pass |
| PostgreSQL Execution Time | **0.131 ms** | < 500 ms | **Pass (~3,800× under budget)** |
| End-to-end Java + JDBC + Spring Data Projection time | **11 ms** | < 500 ms p95 | **Pass (~45× under budget)** |

### Planner Notes

- At 50 rows (~1–2 heap pages), PostgreSQL's cost-based planner intentionally selects a sequential scan (`0.086 ms`) because reading 1 heap page directly is faster than traversing a GiST index plus heap lookup.
- As active technician counts grow across Mumbai (hundreds to thousands of rows across multiple zones), `ST_DWithin(tp.latest_location, ..., :maxMeters)` is sargable against the GiST index `technician_presence_location_gix` (`USING GIST (latest_location)`) and automatically switches to an `Index Scan` / `Bitmap Index Scan` without any query changes.
- Additional supporting indexes created in V6:
  - `idx_dispatch_rounds_active_expires` (partial index `WHERE status = 'ACTIVE'`) for `FOR UPDATE SKIP LOCKED` wave-expiry worker sweeps.
  - `idx_technician_offers_tech_status` (`(technician_id, status, expires_at)`) for Technician Portal offer polling.
  - `idx_technician_offers_request_status` (`(service_request_id, status)`) for single-winner competing-offer closure.
  - `idx_tracking_tokens_booking_active` (partial index `WHERE revoked_at IS NULL`) for instant token revocation on cancel/reassign/completion.

---

## 4. Concurrency & Lock-Ordering Verification

- `Phase5DispatchAndTrackingIT.concurrentAcceptanceAcrossSixTechniciansGuaranteesExactlyOneWinnerAndSingleTrackingLink` launches **6 simultaneous threads** calling `DispatchEngineService.acceptOffer` on the exact same booking.
- Lock acquisition strictly follows **parent -> child** order:
  1. Single conditional atomic SQL `UPDATE service_requests SET status = 'ASSIGNED', assigned_technician_id = :techId ... WHERE id = :requestId AND status IN ('DISPATCHING','OFFERED','REASSIGNING','SEARCHING') AND assigned_technician_id IS NULL`.
  2. Winner locks its own `technician_offers` row (`FOR UPDATE`), marks `ACCEPTED`, and executes a single bulk `UPDATE` marking all competing pending offers `LOST`.
- Result: **1 winner (`ASSIGNED`, `BUSY`), 5 deterministic `409 OFFER_ALREADY_TAKEN` conflicts, 0 deadlocks, 1 customer tracking link queued.**
