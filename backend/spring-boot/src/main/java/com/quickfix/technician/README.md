# `technician` Module

## Responsibility

Manages technician onboarding, identity/skill verification status, private KYC document references, verified service skills, assigned operating areas, versioned agreement acceptance, and account suspension status.

## Owned Data

- `technicians`
- `technician_skills`
- `technician_service_areas`

## Boundaries

- Only `APPROVED` and `ACTIVE` technicians may transition to online presence or receive job offers.
- KYC files are stored in private object storage; only protected references are persisted in PostgreSQL.

## Planned Phase

Phase 3 (Technician portal).
