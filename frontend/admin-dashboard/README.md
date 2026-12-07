# QuickFix Admin Dashboard

Dedicated React + TypeScript (strict mode) web application for QuickFix operations, finance, support, and super-admin staff.

## Separation & Security

- Separate build, environment variables, MFA-protected authentication flow, routes, and deployment artefact from `frontend/technician-portal`.
- Every privileged action is enforced server-side via RBAC (`SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`, `READ_ONLY_ANALYST`) and recorded in `audit_logs`.
- API types will be generated from the OpenAPI contract in `docs/api-contracts/`.

## Feature Structure (`src/features/`)

- `overview/` — Daily bookings, online technicians, active jobs, pending offers, stale GPS alerts, commission receivable, overdue dues.
- `catalogue/` — Dynamic service categories, services, sub-services, issue types, translations, soft deactivation.
- `pricing/` — Effective-dated per-service visiting fees, locality overrides, commission rules across scopes.
- `policies/` — Customer/technician cancellation and no-show policies, dispatch parameters, warranty and weekly remittance policies.
- `technicians/` — Onboarding verification, KYC review, skills/areas, portal access, suspension, full technician financial record.
- `live-map/` — Authorised real-time WebSocket map of online technicians, live/stale indicators, assigned routes, stale-location alerts.
- `bookings/` — Request search, offer wave visibility, manual assignment with audit reason, quote versions, job lifecycle, disputes.
- `collections/` — Direct cash/UPI payment discrepancy queue, weekly commission statements, submitted technician remittances, manual bank/UPI verification.
- `audit/` — Configuration history, financial adjustments, permission changes, and sensitive-data/live-map access logs.

## Status

Repository skeleton only. React + TypeScript + Vite + ESLint + Prettier scaffolding will be added in **Phase 1** and operational modules in **Phase 2+**.
