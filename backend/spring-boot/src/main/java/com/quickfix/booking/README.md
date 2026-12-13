# `booking` Module

## Responsibility

Owns customer addresses, service requests, private booking media references, and (in Phases 5–6) jobs: validates booking capture and pre-assignment cancellation state transitions (`BookingStateMachine`), snapshots applicable visiting-fee, commission, and cancellation policies via `pricing.api.CommercialPolicyResolver`, checks configured operating hours via `configpolicy.api.OperationalPolicyLookupService`, and stores optional customer photos/videos privately via `PrivateObjectStorage`.

## Owned Data

- `customer_addresses`
- `service_requests`
- `service_request_media`
- `jobs` *(Phase 5+)*

## Exported Interfaces (`com.quickfix.booking.api`)

- `BookingCaptureService` — booking preview, `CREATED` request persistence with immutable commercial/cancellation snapshots, private customer media storage, active service-area matching, and pre-assignment customer cancellation.

## Boundaries

- Validates every state transition in domain code and enforces customer ownership (IDOR protection) on cancellation.
- Never charges a customer before technician assignment or when no technician is found (`NO_TECHNICIAN`).

## Implementation Status

- Phase 4 implemented: booking preview, `CREATED` request persistence, private media storage, off-hours scheduling metadata, and pre-assignment cancellation (`CANCELLED`).
- Phases 5–6 will add dispatch/assignment, arrival OTP, execution, and completion confirmation.
