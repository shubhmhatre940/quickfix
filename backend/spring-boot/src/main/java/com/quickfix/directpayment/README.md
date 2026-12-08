# `directpayment` Module

## Responsibility

Records direct customer-to-technician cash and UPI payments with separate technician-reported and customer-confirmed amounts/methods, mandatory UTR references as sole UPI proof (screenshots alone are never accepted), dual-confirmation state transitions (`NOT_REPORTED`, `TECHNICIAN_REPORTED`, `CUSTOMER_CONFIRMED`, `DISPUTED`, `RESOLVED`, `WAIVED/REFUNDED`), and mismatch alerts.

## Owned Data

- `customer_payment_records`

## Boundaries

- QuickFix does not hold, split, or gateway-verify customer-to-technician service payments in V2.0; never label direct payments as gateway-verified.
- Emits payment-confirmed and payment-disputed domain events consumed by `commissionledger` and `admin`.

## Planned Phase

Phase 7 (Direct payment and weekly commission).
