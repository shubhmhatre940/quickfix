# `audit` Module

## Responsibility

Records an immutable, tamper-evident audit trail for all configuration changes (catalogue, visit fees, commission rules, cancellation policies, dispatch/warranty/remittance policies), financial adjustments, remittance verifications, technician status changes, manual assignments, and privileged reads of sensitive customer/KYC/live-map data.

## Owned Data

- `audit_logs`

## Boundaries

- Append-only writes; no update or delete endpoints.
- Captures actor, role, action, target object, before/after snapshot or diff, mandatory reason (where required), timestamp, and request/session metadata without leaking secrets or raw credentials.

## Planned Phase

Phase 1 (foundation) and enforced across Phases 2–9.
