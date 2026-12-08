# ADR-0003: Direct Customer-to-Technician Payment and Weekly Commission Ledger

- **Status**: Accepted
- **Date**: 2026-12-07
- **Plan Reference**: Plan V2.0, Document Control, Sections 1.4, 2.2, 2.3, 2.4, 8, 18.1, Appendix A.3–A.5

## Context

In V2.0, QuickFix does not collect, split, hold, or escrow customer service payments through an integrated payment gateway. Instead, customers pay technicians directly via Cash or UPI, and technicians owe QuickFix a configurable service commission remitted weekly to QuickFix's official business bank/UPI account.

## Decision

1. **Immutable quote and commission snapshots**: At customer quote approval, persist the resolved commission rule ID, version, rate in basis points (`rate_bps`), visiting fee, and commission-base flags (`include_visit_fee_in_commission_base`). Future admin policy edits never mutate historical bookings.
2. **Dual confirmation for direct payments**: Store technician-reported and customer-confirmed payment amounts, methods (`CASH`/`UPI`), and UTR references (required as sole proof for `UPI`; screenshots alone are never accepted) in separate fields (`customer_payment_records`). Any mismatch immediately transitions the record to `DISPUTED` and alerts admin. Never describe direct payments as "gateway-verified".
3. **Append-only commission ledger and weekly statements**: Accrue paise-exact commission entries per eligible job, generate weekly statements carrying forward unpaid balances, allow partial remittances allocated to the oldest outstanding statement, and mark technician-submitted UTRs as `SUBMITTED` (never `PAID`) until a Finance Admin manually reconciles them against QuickFix's official bank/UPI statement.
4. **Accurate financial terminology**: Avoid "payout", "wallet", or "escrow" across code, APIs, and UI for V2.0 direct-payment flows.

## Consequences

### Positive
- Removes payment-aggregator settlement complexity and regulatory escrow risk from the V2.0 pilot.
- Creates an auditable, reconcilable trail that detects discrepancies between approved quotes, technician declarations, and customer confirmations.

### Negative / Trade-offs
- Introduces manual finance reconciliation effort and under-reporting/collusion risk, making dual confirmation, UTR recording, audit logs, and overdue controls core product requirements rather than optional reports.
- Requires CA/legal confirmation of technician agreement, commission invoicing, and GST treatment before live pilot launch (tracked in `docs/go-live-blockers.md`).
