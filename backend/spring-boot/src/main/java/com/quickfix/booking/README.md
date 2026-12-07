# `booking` Module

## Responsibility

Owns customer addresses, service requests, jobs, the booking/job lifecycle state machine (`CREATED` through `COMPLETED` / `DISPUTED` / `CANCELLED` / `NO_TECHNICIAN`), arrival OTP/check-in, completion confirmation, and policy-snapshotted cancellation records.

## Owned Data

- `customer_addresses`
- `service_requests`
- `jobs`

## Boundaries

- Validates every state transition in domain code and snapshots applicable visiting-fee and cancellation policies at booking confirmation.
- Never charges a customer when no technician is found (`NO_TECHNICIAN`).

## Planned Phase

Phase 4 (request creation/cancellation), Phase 5 (assignment), and Phase 6 (arrival, execution, completion).
