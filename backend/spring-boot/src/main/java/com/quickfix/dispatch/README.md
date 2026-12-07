# `dispatch` Module

## Responsibility

Executes PostGIS eligibility queries and candidate ranking, drives progressive radius/area offer waves with persistent offer expiry timers, and enforces atomic first-valid acceptance so at most one technician wins an assignment.

## Owned Data

- `dispatch_rounds`
- `technician_offers`

## Boundaries

- Coordinates with `technician`, `presence`, `tracking`, and `booking` through service interfaces and domain events.
- Prevents re-notifying declined/expired candidates for the same request and handles reassignment when an assigned technician cancels.

## Planned Phase

Phase 5 (Dispatch and live tracking).
