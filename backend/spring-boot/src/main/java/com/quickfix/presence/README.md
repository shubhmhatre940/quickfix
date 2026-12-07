# `presence` Module

## Responsibility

Owns technician online/offline sessions, session expiry/renewal (configurable; proposed default 2 hours), and the availability state machine (`OFFLINE`, `LOGIN_PENDING`, `WAITING_FOR_LOCATION`, `AVAILABLE`, `BUSY`, `PAUSED`, `LOCATION_STALE`, `SUSPENDED`).

## Owned Data

- `technician_presence`

## Boundaries

- Keeps current presence state separate from append-only GPS snapshot history owned by `tracking`.
- Allows transitioning to `AVAILABLE` only after verifying technician approval and location-sharing requirements via `technician` and `tracking` interfaces.

## Planned Phase

Phase 3 (Technician portal).
