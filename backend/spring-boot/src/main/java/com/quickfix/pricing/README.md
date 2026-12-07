# `pricing` Module

## Responsibility

Manages versioned, effective-dated commercial policies controlled from the admin dashboard: per-service visiting fees (with optional locality overrides), hierarchical commission rules (`TECHNICIAN_SERVICE` → `TECHNICIAN` → `SERVICE` → `CATEGORY` → `GLOBAL`), and actor-specific cancellation/no-show policies.

## Owned Data

- `service_fee_configs`
- `commission_rules`
- `cancellation_policies`

## Boundaries

- Never overwrites historical effective-dated rows; emits audit events on every policy change.
- Provides policy resolution interfaces so `booking` and `quotation` can persist immutable snapshots at booking confirmation and quote approval.

## Planned Phase

Phase 2 (Dynamic admin configuration).
