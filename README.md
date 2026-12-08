# QuickFix

**QuickFix** is a WhatsApp-first hyperlocal home-services marketplace connecting households and small businesses with verified local electricians, plumbers, carpenters, and other service professionals.

The single source of truth for product, business, and technical requirements is [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx).

## Product Overview (V2.0 Operating Model)

- **Customer channel (WhatsApp)**: Customers discover dynamic services, describe issues, share locations, confirm bookings, approve itemised quotations, confirm direct payments, and trigger warranties or repeat bookings via the Meta WhatsApp Business Cloud API.
- **Technician channel (Responsive Web Portal + WhatsApp alerts)**: Technicians manage their profiles, verified skills, service areas, online/offline availability, consent-based live GPS sharing, incoming offers, job lifecycles, itemised quotes, direct payment declarations, and weekly commission dues in a dedicated mobile-first web portal.
- **Customer live tracking page**: Assigned customers receive a short-lived, booking-scoped signed URL in WhatsApp (`/track/{signedToken}`) showing only their assigned technician's live or last-known position and job status — no app installation required.
- **Admin channel (Separate Admin Dashboard)**: Authorised staff manage the dynamic service catalogue, per-service visiting fees, versioned commission rules, cancellation/no-show policies, technician verification, live operations map, bookings/disputes, weekly commission statements, manual bank/UPI remittance reconciliation, warranties, promotions, and audit logs.
- **Direct payment & weekly commission**: Customers pay technicians directly via Cash or UPI. QuickFix records dual confirmation (technician report + customer WhatsApp confirmation), accrues paise-exact commission from immutable quote snapshots, generates weekly commission statements, and reconciles manual technician remittances to QuickFix's official business account.
- **Live location transparency**: Browser Geolocation (`watchPosition`) operates over HTTPS only while the technician grants permission and keeps the portal active. If updates pause or expire beyond the configured staleness threshold, the system accurately displays `LAST UPDATED` / `STALE` rather than falsely advertising live tracking.

## Repository Structure

Aligned with **Section 10.2** of the V2.0 Technical & Business Plan:

```text
quickfix/
├── .github/
│   └── workflows/
│       └── ci.yml                       # Repository hygiene & Phase 1+ build/lint/test pipeline
├── backend/
│   └── spring-boot/                     # Java 21 + Spring Boot modular monolith
│       ├── .env.example
│       └── src/main/java/com/quickfix/
│           ├── identity/                # Auth, admin MFA, RBAC, sessions
│           ├── whatsapp/                # Meta Cloud API webhooks, menus, outbox
│           ├── catalogue/               # Dynamic categories, services, service areas
│           ├── pricing/                 # Effective-dated visit fees, commission & cancellation rules
│           ├── technician/              # Profiles, KYC refs, skills, operating areas
│           ├── presence/                # Online/offline sessions & availability state machine
│           ├── tracking/                # Browser GPS snapshots, staleness, WebSocket & tokens
│           ├── dispatch/                # PostGIS matching, waves, atomic first-valid acceptance
│           ├── booking/                 # Requests, addresses, job lifecycle, arrival OTP
│           ├── quotation/               # Versioned quotes & immutable commission snapshots
│           ├── directpayment/           # Direct cash/UPI dual confirmation & mismatch disputes
│           ├── commissionledger/        # Paise-exact commission ledger & audited adjustments
│           ├── weeklyremittance/        # Weekly statements, UTR submissions & reconciliation
│           ├── warranty/                # Workmanship warranty policies & claims
│           ├── retention/               # Coupons, atomic redemptions, referrals, repeat booking
│           ├── admin/                   # Role-protected admin APIs & operational summaries
│           └── audit/                   # Immutable config, financial & sensitive-access audit log
├── frontend/
│   ├── technician-portal/               # Separate React + TypeScript (strict) responsive app
│   │   ├── .env.example
│   │   └── src/features/                # profile, presence, location, offers, jobs, commission
│   ├── admin-dashboard/                 # Separate React + TypeScript (strict) admin app
│   │   ├── .env.example
│   │   └── src/features/                # overview, catalogue, pricing, policies, technicians,
│   │                                    # live-map, bookings, collections, audit
│   └── customer-tracking/               # Lightweight token-protected customer tracking page
│       ├── .env.example
│       └── src/
├── database/
│   ├── migrations/                      # Flyway SQL migrations (sole schema change path)
│   └── seed/                            # Synthetic local dev/test seed scripts only
├── docs/
│   ├── ENGINEERING_RULES.md             # Mandatory engineering, security & quality rules
│   ├── architecture.md                  # System architecture, module boundaries & data flows
│   ├── assumptions.md                   # Recorded assumptions & pending founder decisions
│   ├── SRS.md                           # Software Requirements index referencing Plan V2.0
│   ├── adr/                             # Architecture Decision Records
│   ├── api-contracts/                   # Exported OpenAPI specs for TS type generation
│   └── phases/                          # Phase execution plans (phase-1.md .. phase-9.md)
├── infrastructure/
│   ├── docker/                          # Dockerfiles & local Docker Compose (Phase 1+)
│   └── deployment/                      # Deployment configs, backups & runbooks (Phase 1 & 9)
├── .editorconfig
├── .env.example
├── .gitattributes
├── .gitignore
├── CHANGELOG.md
├── LICENSE
└── README.md
```

## Current Status

> **Repository Foundation Initialised (Pre-Phase 1)**: The monorepo layout, engineering rules, architecture docs, ADRs, environment templates, and CI skeleton are in place. Application build files, source code, Flyway migrations, and Docker stacks will be created starting in **Phase 1**.

## Prerequisites

To build and run QuickFix once Phase 1 scaffolding is added:

- **Java 21** (Temurin / OpenJDK 21)
- **Node.js 22+ LTS** (with `npm`)
- **Docker Desktop** (for local PostgreSQL + PostGIS, Testcontainers, and local object storage)
- **Git 2.40+**

## Environment Setup

Never commit real `.env` files, API keys, signing secrets, KYC files, or real personal data. Copy the placeholder templates locally before running services:

```bash
cp .env.example .env
cp backend/spring-boot/.env.example backend/spring-boot/.env
cp frontend/technician-portal/.env.example frontend/technician-portal/.env.local
cp frontend/admin-dashboard/.env.example frontend/admin-dashboard/.env.local
cp frontend/customer-tracking/.env.example frontend/customer-tracking/.env.local
```

Replace every `CHANGE_ME_*` placeholder with locally generated development values.

## How to Run (From Phase 1 Onwards)

Exact commands will be updated as each service is scaffolded in Phase 1:

1. **Start local infrastructure (PostgreSQL + PostGIS & private object storage)**:
   ```bash
   docker compose -f infrastructure/docker/docker-compose.yml up -d
   ```
2. **Run backend (Spring Boot + Flyway migrations)**:
   - Navigate to `backend/spring-boot/` and run the Maven/Gradle wrapper (`./mvnw spring-boot:run` or `./gradlew bootRun`).
   - Run formatters, linters, and tests (including Testcontainers + PostGIS) before every commit.
3. **Run frontend applications independently** (each runs on its own origin/port):
   - `frontend/technician-portal`: `npm ci && npm run dev` (default port `5173`)
   - `frontend/admin-dashboard`: `npm ci && npm run dev` (default port `5174`)
   - `frontend/customer-tracking`: `npm ci && npm run dev` (default port `5175`)
4. **Run full verification locally**:
   - Backend: Spotless check, Checkstyle, unit/integration/concurrency tests.
   - Frontends: Prettier check, ESLint, TypeScript strict type-check (`tsc --noEmit`), tests, and production build.

## Git Workflow

- `main` is always stable and releasable. Never commit directly to `main` after the initial commit and never force-push.
- Create one branch per phase from `main`: `phase/<number>-<short-slug>`.
- Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) (`feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `build`, `ci`, `perf`, `security`), with subject max 72 characters.
- Run relevant formatters, linters, and tests before every commit.
- At the end of each phase: update `CHANGELOG.md`, push the phase branch, merge into `main` using `git merge --no-ff`, push `main`, and create an annotated tag `phase-<number>-complete`.

## Documentation Index

- [Founder Decision Register (Binding)](docs/decision-register.md)
- [Go-Live Blockers & Test-Mode Rules](docs/go-live-blockers.md)
- [Engineering Rules](docs/ENGINEERING_RULES.md)
- [System Architecture](docs/architecture.md)
- [Assumptions & Open Decisions](docs/assumptions.md)
- [Software Requirements Index](docs/SRS.md)
- [Architecture Decision Records](docs/adr/README.md)
- [Phase Roadmap](docs/phases/README.md)
- [API Contracts](docs/api-contracts/README.md)
- [Changelog](CHANGELOG.md)
