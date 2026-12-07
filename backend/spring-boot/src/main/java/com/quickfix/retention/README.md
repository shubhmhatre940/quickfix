# `retention` Module

## Responsibility

Manages promotional coupons (eligibility, minimum order, expiry, usage caps, atomic redemption), referral tracking, repeat-booking eligibility checks, and future HomeCare membership campaigns.

## Owned Data

- `coupons`
- `coupon_redemptions`
- `referrals`

## Boundaries

- Enforces atomic redemption to prevent double-spend.
- Discounts never reduce a technician's share without prior disclosed agreement.

## Planned Phase

Phase 8 (Retention and operational admin).
