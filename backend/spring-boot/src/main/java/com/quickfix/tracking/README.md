# `tracking` Module

## Responsibility

Handles consent-based browser Geolocation updates from the technician portal, stores timestamped PostGIS `GEOGRAPHY(POINT, 4326)` snapshots with accuracy and source, evaluates freshness/staleness states (`LIVE`, `DEGRADED`, `STALE`, `PERMISSION_DENIED`, `GPS_UNAVAILABLE`, `STOPPED`), publishes WebSocket updates to the admin live map, and issues/validates short-lived booking-scoped customer tracking tokens.

## Owned Data

- `technician_location_snapshots`

## Boundaries

- Accepts updates only for authenticated technicians with active online sessions and enabled location sharing.
- Never advertises stale coordinates as live and never logs raw GPS coordinates.
- Revokes customer tracking visibility immediately upon job completion or cancellation.

## Planned Phase

Phase 3 (GPS ingestion & portal status) and Phase 5 (WebSocket distribution, admin live map, customer tracking link).
