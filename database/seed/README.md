# Database Seed Data

Controlled, idempotent seed scripts for **local development and test environments only**.

## Rules

- Never store real personal data (real phone numbers, addresses, KYC identifiers, bank/UPI details) in seed scripts.
- Use synthetic test fixtures only (e.g., E.164 reserved test numbers, synthetic coordinates inside a test locality).
- Production bootstrap data (such as initial Super Admin creation or pilot catalogue configuration) must follow secure operational procedures, never hardcoded default credentials in Git.

## Status

No seed scripts yet. Synthetic local seed data will be added starting in **Phase 1–2**.
