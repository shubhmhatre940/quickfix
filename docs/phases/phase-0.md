# Phase 0 Plan — Binding Founder Decisions & Go-Live Blockers

- **Branch**: `phase/0-decisions` (branched from `main`)
- **Date**: 2026-12-08
- **Scope**: Documentation only — **no application code**.

## Objective

Record all confirmed founder business, operational, and development-mode decisions as binding governance artifacts so Phases 1–9 implement admin-configurable defaults with zero hardcoded business rules and clear pre-pilot safety guardrails.

## Deliverables

1. **`docs/decision-register.md`**: Binding Founder Decision Register recording all 16 confirmed decisions (status `CONFIRMED`, date `2026-12-08`), including India Post verification of the Azad Nagar, Andheri West, Mumbai PIN code (`400053`), seeded defaults, and admin-configurability mappings.
2. **`docs/go-live-blockers.md`**: Register of all four `NOT YET AVAILABLE` pre-pilot items (official company bank account & UPI ID, production domain name, legal agreements with CA/lawyer review, Meta Business verification), detailing what is required before real customers and real money and enforcing mandatory `TEST MODE` / `PLACEHOLDER` labels.
3. **`docs/ENGINEERING_RULES.md`**: Add mandatory governance rule requiring every phase to read `docs/decision-register.md` first, never hardcode any value from it, make every value admin-configurable seeded as default, and follow `docs/go-live-blockers.md` test-mode guardrails.
4. **`docs/SRS.md`**: Align requirements index and add explicit binding overrides/confirmations superseding Plan V2.0 planning examples (e.g., 12% commission default & 5%–25% range, dense-urban dispatch waves, operating hours gate, UTR-only UPI proof, 4 core admin roles, test-mode labelling).
5. **`docs/architecture.md`**: Resolve all conflicts with binding founder decisions (GPS intervals & staleness, operating-hours dispatch gate & dense-urban waves, UTR-only UPI proof, weekly overdue pause guardrail, RBAC role alignment, and Meta test phone / tunnel / `TEST MODE` development boundaries).
6. **`docs/assumptions.md`**, **`README.md`**, **`CHANGELOG.md`**: Sync assumptions register with confirmed decisions, link new governance documents in root README, and update changelog.

## Verification & Release

- Confirm zero application code files and zero secrets/forbidden files are touched.
- Commit each file change separately using Conventional Commits (`docs: ...`).
- Push `phase/0-decisions`, merge into `main` with `git merge --no-ff`, create annotated tag `phase-0-decisions-complete`, and push `main` and tags (stopping and reporting clearly if remote repository/auth blocks pushing).
