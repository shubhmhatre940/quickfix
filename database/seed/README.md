# Database Seed Data

Controlled, idempotent Flyway repeatable seed scripts for **`local` and `test` profiles ONLY** (`spring.flyway.locations: classpath:db/migration,classpath:db/seed`). `staging` and `production` profiles load `classpath:db/migration` exclusively and never execute seed files automatically.

## Files

- [`R__phase2_seed_data.sql`](R__phase2_seed_data.sql) — Seeds the binding Phase 2 defaults from [`docs/seed/phase-2-seed-data.md`](../docs/seed/phase-2-seed-data.md) and [`docs/decision-register.md`](../docs/decision-register.md):
  - Pilot service area: Azad Nagar, Andheri West, Mumbai (`400053`, `Asia/Kolkata`)
  - 3 categories (`electrician`, `plumber`, `carpenter`), 15 sub-services, 48 issue types with `en`, `hi`, `mr` labels (`hi` & `mr` marked `NEEDS_REVIEW`)
  - Placeholder visiting fees in integer paise (`19900`, `24900`, `29900`, `34900`, `visit_fee_adjustable_in_quote = true`, `commissionable_flag = false`, `is_placeholder_fee = true`)
  - Global commission rule (`1200` bps = 12%, bounds `500..2500` bps, labour-only, zero initial overrides)
  - 4 cancellation/no-show actor policies (all fees disabled by default, `15`-minute wait, `RECORDED_MANUAL`)
  - Dense-urban dispatch settings (`0-1`, `1-2`, `2-3` km, max `5 km`, `15s` offer window, batch size `3`, `09:00-21:00 IST`)
  - Placeholder 7-day warranty policy and weekly remittance policy (`SUNDAY`/`MONDAY`/`WEDNESDAY`, `3-day` grace)

## Rules

- Never store real personal data, real KYC documents, or real bank/UPI credentials in seed scripts.
- All inserts are idempotent (`ON CONFLICT DO NOTHING`) so re-runs never overwrite admin edits.
