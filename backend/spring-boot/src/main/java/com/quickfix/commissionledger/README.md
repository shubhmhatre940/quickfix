# `commissionledger` Module

## Responsibility

Calculates paise-exact commission due to QuickFix per eligible completed job from the locked quote/commission snapshot (`round(commission_base_paise * rate_bps / 10000)`), maintains append-only ledger entries, processes admin-approved debit/credit adjustments, and computes technician running balances.

## Owned Data

- `commission_ledger_entries`

## Boundaries

- Uses integer paise exclusively (never float/double) with a single documented rounding rule.
- Never silently deletes or overwrites commission entries; disputes are flagged and resolved via audited adjustments.

## Planned Phase

Phase 7 (Direct payment and weekly commission).
