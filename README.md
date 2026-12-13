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
│           ├── catalogue/               # Dynamic categories, services, issues, labels, areas, bot cache
│           ├── pricing/                 # Effective-dated visit fees, commission, cancellation & resolver
│           ├── configpolicy/            # Versioned dispatch, operating hours, warranty & remittance rules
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
│   ├── field-testing.md                 # Manual Android/iOS HTTPS browser GPS field-test checklist
│   ├── whatsapp-setup.md                # Meta Cloud API sandbox, tunnel & local simulator guide
│   ├── whatsapp-templates.md            # Meta UTILITY templates in EN/HI/MR with env overrides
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

> **Phase 4 Complete — WhatsApp Customer Journey (Booking Capture)**: Implemented Flyway V4 (`customers`, `customer_addresses` with PostGIS `GEOGRAPHY(POINT, 4326)` + GiST index, `service_requests` with immutable integer-paise commercial & cancellation snapshots, `service_request_media`, `webhook_events`, `conversations`, `whatsapp_outbox_messages`), public CSRF-exempt `GET`/`POST /api/webhooks/whatsapp` protected by verify token, constant-time HMAC-SHA256 `X-Hub-Signature-256`, and `WebhookRateLimiter` (all other unmapped routes remain deny-by-default), fail-fast Meta env validation in non-local profiles (while permitting `WHATSAPP_PROVIDER_MODE=fake` in local/test), persist-before-process idempotency & out-of-order tolerance, phone-based sender role resolution, dynamic reply-button/paginated-list menus (`WhatsAppMenuLimitsProperties`), EN/HI/MR message bundles, explicit conversation state machine with timeouts/cancel/restart/off-hours scheduling (`FD-02`), transactional outbox with 24h window enforcement (`WhatsAppTemplateResolver`), `MetaCloudWhatsAppProvider` + `FakeWhatsAppProvider` + local-only simulator, and booking creation (`CREATED`) & pre-assignment cancellation (`CANCELLED`). Dispatch & live customer tracking begin in Phase 5.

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

## How to Run Locally

### 1. Copy Environment Templates (Never Commit Real `.env` Files)

```bash
cp .env.example .env
cp backend/spring-boot/.env.example backend/spring-boot/.env
cp frontend/admin-dashboard/.env.example frontend/admin-dashboard/.env.local
cp frontend/technician-portal/.env.example frontend/technician-portal/.env.local
cp frontend/customer-tracking/.env.example frontend/customer-tracking/.env.local
```

Replace every `CHANGE_ME_*` placeholder in `.env` and `backend/spring-boot/.env` (secrets must be at least 32 characters; `PII_ENCRYPTION_KEY_BASE64` must decode to exactly 32 bytes for AES-256-GCM).

### 2. Start Local PostgreSQL + PostGIS (Loopback-Only `127.0.0.1:5432`)

```bash
docker compose --env-file .env -f infrastructure/docker/docker-compose.yml up -d postgres
```

On first startup, Docker runs `database/roles.sql` to enable `postgis`/`pgcrypto` and create least-privilege roles (`quickfix_migrator`, `quickfix_app`, `quickfix_readonly`, `quickfix_backup`). After V1 Flyway runs, re-apply `database/roles.sql` per [`database/README.md`](database/README.md) so table-level revocations (`audit_logs` append-only, restricted `quickfix_readonly`) are applied.

### 3. Run the Backend (`backend/spring-boot`, Java 21)

Ensure `JAVA_HOME` points to **JDK 21**, export variables from `backend/spring-boot/.env`, and run:

- **Linux / macOS**:
  ```bash
  cd backend/spring-boot
  set -a && source .env && set +a
  ./mvnw spring-boot:run
  ```
- **Windows PowerShell**:
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
  $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
  Get-Content backend\spring-boot\.env | Where-Object { $_ -and -not $_.StartsWith('#') } | ForEach-Object {
    $k, $v = $_ -split '=', 2; [Environment]::SetEnvironmentVariable($k, $v, 'Process')
  }
  Set-Location backend\spring-boot
  .\mvnw.cmd spring-boot:run
  ```

- Health / Readiness: `http://localhost:8080/actuator/health`, `http://localhost:8080/actuator/health/readiness`
- OpenAPI / Swagger UI (`local` profile only): `http://localhost:8080/swagger-ui.html` and `http://localhost:8080/v3/api-docs`

### 4. Run Each Frontend Independently

Each frontend runs on its own origin with its own `package.json`:

- **Admin Dashboard** (`http://localhost:5174`):
  ```bash
  cd frontend/admin-dashboard && npm ci && npm run dev
  ```
- **Technician Portal** (`http://localhost:5173`):
  ```bash
  cd frontend/technician-portal && npm ci && npm run dev
  ```
- **Customer Tracking** (`http://localhost:5175`):
  ```bash
  cd frontend/customer-tracking && npm ci && npm run dev
  ```

### 5. Run Full Verification Suite Locally

- **Backend** (Spotless check, Checkstyle, ArchUnit, unit tests, and Testcontainers PostGIS integration tests — requires Docker Desktop):
  ```bash
  cd backend/spring-boot
  ./mvnw spotless:check checkstyle:check verify   # or .\mvnw.cmd on Windows
  ```
- **Frontends** (run in `frontend/admin-dashboard`, `frontend/technician-portal`, and `frontend/customer-tracking`):
  ```bash
  npm run format:check && npm run lint && npm run typecheck && npm test && npm run build
  ```
- **Regenerate Frontend API Types from Exported OpenAPI Contract**:
  ```bash
  npm run generate:api
  ```
- **Run Full Container Stack (Optional)**:
  ```bash
  docker compose --env-file .env -f infrastructure/docker/docker-compose.yml --profile apps up -d --build
  ```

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
