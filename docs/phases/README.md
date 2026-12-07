# Phase Plans

Per engineering workflow Step 4, every implementation phase begins with a short phase plan committed at `docs/phases/phase-<n>.md` before code is written.

## Roadmap Overview (Plan V2.0, Section 15.1)

| Phase | Name | Main Output | Branch Pattern |
| --- | --- | --- | --- |
| 0 | Business decisions | Founder decision register signed; agreements and terms drafted | *(Non-code governance)* |
| 1 | Repository and security foundation | Separate backend & frontend apps, PostgreSQL/PostGIS, Flyway, auth, RBAC, logging, secret management | `phase/1-foundation` |
| 2 | Dynamic admin configuration | Service catalogue CRUD, visit fees, commission rules, cancellation/no-show policies, audit | `phase/2-admin-config` |
| 3 | Technician portal | Login, profile, skills/areas, online/offline, GPS consent/watch, portal status | `phase/3-technician-portal` |
| 4 | WhatsApp customer journey | Dynamic menu, issue capture, media, location/address, confirmation, notifications | `phase/4-whatsapp-customer` |
| 5 | Dispatch and live tracking | PostGIS matching, waves, expiry, atomic assignment, GPS ingestion, WebSocket, maps, tracking link | `phase/5-dispatch-tracking` |
| 6 | Quote and job lifecycle | Arrival OTP/check-in, versioned quotes, customer approval, status transitions, evidence, completion | `phase/6-quote-job-lifecycle` |
| 7 | Direct payment and weekly commission | Dual confirmation, discrepancy alerts, paise ledger, weekly statements, remittance & manual reconciliation | `phase/7-payment-commission` |
| 8 | Retention and operational admin | Warranty, claims, coupons, referrals, repeat booking, dashboard reports, technician financial record | `phase/8-retention-admin` |
| 9 | Pilot hardening | Security review, GPS field tests, backups/restore, load/concurrency tests, runbook, release | `phase/9-pilot-hardening` |
