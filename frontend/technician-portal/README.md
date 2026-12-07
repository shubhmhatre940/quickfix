# QuickFix Technician Portal

Dedicated mobile-first React + TypeScript (strict mode) responsive web application (optionally installable as a PWA) for QuickFix technicians.

## Separation & Security

- Separate build, environment variables, auth session, routes, and deployment artefact from `frontend/admin-dashboard`.
- Never shares privileged admin modules or relies on frontend role checks for security; all authorisation is enforced by the Spring Boot backend.
- API types will be generated from the OpenAPI contract in `docs/api-contracts/`.

## Feature Structure (`src/features/`)

- `profile/` — Technician profile, verified skills, KYC upload flow, service areas, agreement acceptance.
- `presence/` — Online/offline session toggle, session expiry indicator, availability status.
- `location/` — Consent-based Browser Geolocation (`watchPosition`) over HTTPS, live/stale/permission state banner.
- `offers/` — Incoming job offers, countdown timers, accept/decline actions.
- `jobs/` — Active and historical jobs, navigation link, arrival OTP, itemised quotation submission, job status transitions, direct cash/UPI payment reporting.
- `commission/` — Weekly commission statements, official QuickFix business bank/UPI remittance instructions, UTR submission, outstanding balance.

## Important Technical Note

Browser geolocation works only on HTTPS while the technician grants permission and the portal remains active. It is not guaranteed background tracking; the UI must accurately show `LIVE` vs `LAST UPDATED` / `STALE`.

## Status

Repository skeleton only. React + TypeScript + Vite + ESLint + Prettier scaffolding will be added in **Phase 1** and feature implementation in **Phase 3+**.
