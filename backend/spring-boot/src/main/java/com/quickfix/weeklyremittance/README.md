# `weeklyremittance` Module

## Responsibility

Generates weekly commission statements per technician (`DRAFT`, `PUBLISHED`, `PARTIALLY_PAID`, `PAID`, `OVERDUE`, `DISPUTED`, `CLOSED`), records technician remittance submissions (amount, UTR, date, proof reference) to QuickFix's official business account, and supports manual finance-admin bank/UPI reconciliation and partial remittance allocation to the oldest outstanding statement.

## Owned Data

- `weekly_commission_statements`
- `commission_remittances`

## Boundaries

- Remittances submitted by technicians are marked `SUBMITTED` and never `PAID`/`SETTLED` until manually verified by an authorised Finance Admin.
- Overdue handling follows versioned remittance policy thresholds and audit rules.

## Planned Phase

Phase 7 (Direct payment and weekly commission).
