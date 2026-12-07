# ADR-0004: Consent-Based Browser Geolocation Live Tracking with Explicit Staleness

- **Status**: Accepted
- **Date**: 2026-12-07
- **Plan Reference**: Plan V2.0, Document Control, Sections 4, 6.2–6.3, 12.3, 13.3, 14, Appendix A.1–A.2

## Context

V2.0 replaces WhatsApp-only technician interaction with a dedicated responsive technician web portal (no native Android/iOS app in pilot) and introduces live location tracking for dispatch, the admin live operations map, and a secure customer tracking link. Browser geolocation cannot guarantee uninterrupted background execution once a user closes the tab, locks the phone, or the OS suspends the browser.

## Decision

1. **Consent-based browser capture**: Over HTTPS, after explicit technician consent on `GO ONLINE`, the technician portal uses `navigator.geolocation.watchPosition()` to post authenticated location updates (coordinates, accuracy, timestamp, source, presence/job context) to the backend.
2. **Separate presence vs. append-only snapshots**: Keep mutable online presence state (`technician_presence`) separate from append-only `technician_location_snapshots` (subject to retention cleanup). Stop ingestion immediately when the technician goes `OFFLINE` or the session expires.
3. **Honest freshness & staleness states**: Track explicit location states (`LIVE`, `DEGRADED`, `STALE`, `PERMISSION_DENIED`, `GPS_UNAVAILABLE`, `STOPPED`). If no fresh update arrives within the configured staleness threshold (initial proposal: 45 seconds en route), mark the location `STALE` and display `LAST UPDATED` rather than advertising live tracking.
4. **Scoped real-time distribution**: Push permitted updates over WebSocket to authorised operational staff (`/topic/admin/live-operations`, access audited) and to a short-lived, unguessable, booking-scoped customer tracking link (`GET /track/{signedToken}` + `/topic/booking/{id}/technician-location`) that reveals only the assigned technician and expires immediately on job completion or cancellation.
5. **Privacy**: Never log raw GPS coordinates in application logs.

## Consequences

### Positive
- Delivers zero-install live tracking for both technicians and customers across low-cost mobile devices in the V2.0 pilot.
- Protects customer and technician privacy through strict token scoping, consent controls, and immediate stop on offline/closure.

### Negative / Trade-offs
- Cannot match native background GPS reliability if the technician closes or backgrounds the browser; field testing on low-cost Android devices (Phase 9) is mandatory, and a native app remains a future option if pilot metrics show unacceptable stale-location rates.
