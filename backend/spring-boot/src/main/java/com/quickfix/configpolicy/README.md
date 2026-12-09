# `configpolicy` Module

## Responsibility

Owns versioned, effective-dated operational policy configurations controlled from the Admin Dashboard: dense-urban dispatch waves and operating hours (`dispatch_policy_configs`), workmanship warranty policies (`warranty_policy_configs`), and weekly commission remittance cycle/overdue policies (`weekly_remittance_policy_configs`).

## Owned Data

- `dispatch_policy_configs`
- `warranty_policy_configs`
- `weekly_remittance_policy_configs`

## Boundaries

- Never overwrites historical policy rows; every change appends a new versioned row with mandatory change reason, optional second-approver gate, and an immutable `audit_logs` before/after record.
- Exposes read-only policy lookup interfaces in `com.quickfix.configpolicy.api` for `dispatch`, `warranty`, and `weeklyremittance` modules.

## Planned Phase

Phase 2 (Dynamic admin configuration).
