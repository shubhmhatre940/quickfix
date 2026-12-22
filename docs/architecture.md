# QuickFix System Architecture (V2.0)

This document captures the technical architecture of QuickFix derived from [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx) and aligned with the binding founder decisions in [`docs/decision-register.md`](decision-register.md) and pre-pilot guardrails in [`docs/go-live-blockers.md`](go-live-blockers.md). It must be kept updated as each phase is implemented, with major decisions recorded in [`docs/adr/`](adr/README.md).

> **Configuration Rule**: All operational, commercial, dispatch, schedule, and tracking values below represent **seeded admin-configurable defaults** from [`docs/decision-register.md`](decision-register.md) and must never be hardcoded in application code.

---

## 1. High-Level System Context

QuickFix uses a **Java 21 + Spring Boot modular monolith** backed by **PostgreSQL + PostGIS** and private object storage, serving four distinct user-facing channels (localised in **English, Hindi, and Marathi** for customer flows):

```mermaid
flowchart TB
    subgraph Channels["Client & Messaging Channels"]
        WA["Customer Channel<br/>WhatsApp Business Chatbot (EN / HI / MR)"]
        TP["Technician Channel<br/>Responsive Web Portal (React + TS)"]
        CT["Customer Tracking Page<br/>Token-Scoped Web View (React + TS)"]
        AD["Admin Channel<br/>Separate Admin Dashboard (React + TS)"]
    end

    subgraph External["External Services"]
        META["Meta WhatsApp Cloud API<br/>(Dev: Test Number + Recipient List + Tunnel)"]
        TILES["Map Tile Provider (Leaflet)"]
    end

    subgraph Backend["Spring Boot Modular Monolith (Java 21)"]
        API["REST APIs + RBAC + Rate Limiting"]
        WS["WebSocket / STOMP Real-Time Layer"]
        WORKERS["Transactional Outbox & Scheduled Workers"]
    end

    subgraph Data["Private Data & Storage Tier"]
        PG[("PostgreSQL + PostGIS<br/>(System of Record)")]
        OBJ[("Private Object Storage<br/>(KYC & Job Evidence)")]
    end

    WA <--> META
    META <-->|"Signed Webhooks / Outbound API"| API
    TP <-->|"HTTPS REST + Browser GPS"| API
    TP <-->|"WSS Offers / Job Updates"| WS
    AD <-->|"HTTPS REST (MFA + RBAC)"| API
    AD <-->|"WSS Live Operations Map"| WS
    CT <-->|"GET /track/{signedToken}"| API
    CT <-->|"WSS Booking-Scoped Location"| WS
    TP -.-> TILES
    AD -.-> TILES
    CT -.-> TILES

    API --> PG
    WS --> PG
    WORKERS --> PG
    WORKERS --> META
    API --> OBJ
```

---

## 2. Backend Modular Monolith (`backend/spring-boot`)

All backend code lives under `com.quickfix.*` in 18 cohesive domain modules (Plan V2.0, Section 10.2, plus `configpolicy` documented in [`docs/adr/0007-versioned-config-and-catalogue-caching.md`](adr/0007-versioned-config-and-catalogue-caching.md)).

### Layered Dependency Direction (Inside Every Module)

```text
controller (DTOs, Bean Validation, RBAC, OpenAPI)
    └──> application service (use-case orchestration, transactions, audit hooks)
             └──> domain (entities, value objects, state machines, policy rules)
                      └──> repository / adapter (Spring Data / PostGIS / external clients)
```

### Cross-Module Communication Rules

- Modules **only** call other modules through exported **application service interfaces** or **domain events**.
- Direct cross-module repository imports or cross-module table joins bypassing ownership are forbidden.
- Every configuration, financial, remittance, and privileged-access change emits an immutable entry through the `audit` module.

### Module Ownership Map

| Module | Core Responsibility | Primary Tables |
| --- | --- | --- |
| `identity` | Auth, admin MFA, RBAC, sessions, and WhatsApp sender role resolution from registered phone numbers (`customers` + `users`) | `users`, `customers`, `technician_credentials` |
| `whatsapp` | Meta Cloud API `GET`/`POST /api/webhooks/whatsapp` (verify token + `X-Hub-Signature-256` + rate limit), persist-before-process idempotent `webhook_events`, explicit EN/HI/MR conversation state machine with timeouts/cancel/restart/off-hours scheduling, dynamic reply-button/paginated-list menus (`WhatsAppMenuLimitsProperties`), 24h-window transactional outbox with retries & delivery status tracking, `WhatsAppTemplateResolver`, and `MetaCloudWhatsAppProvider` / `FakeWhatsAppProvider` + local simulator | `conversations`, `webhook_events`, `whatsapp_outbox_messages` |
| `catalogue` | Dynamic categories (seeded: Electrician, Plumber, Carpenter), sub-services, 48 issue types, EN/HI/MR labels (`translation_review_status`), service areas (Azad Nagar `400053`), short-lived cached active bot read API invalidated on every admin write | `service_categories`, `services`, `service_issue_types`, `localised_labels`, `service_areas` |
| `pricing` | Append-only effective-dated visit fees (integer paise, test placeholders), 5-scope commission rules (seeded `12%`, dynamic bounds `5%`–`25%`), 4-actor cancellation policies (disabled by default), optional second-approver workflow, and `CommercialPolicyResolver` for booking snapshots | `service_fee_configs`, `commission_rules`, `cancellation_policies` |
| `configpolicy` | Append-only effective-dated dense-urban dispatch waves & IST operating hours, workmanship warranty terms (placeholder), weekly remittance cycle policies (placeholder), and tracking/presence policies (intervals, staleness, session expiry, retention, agreement version) with audit diffs and second-approver gate | `dispatch_policy_configs`, `warranty_policy_configs`, `weekly_remittance_policy_configs`, `tracking_presence_policy_configs` |
| `technician` | Onboarding provisioning, admin verification workflow (`PENDING`/`APPROVED`/`REJECTED`/`SUSPENDED`), profile/skills/service areas, versioned placeholder terms acceptance, private KYC document metadata + audited downloads (`ADMIN_DOCUMENT_ACCESSED`), and technician support tickets | `technicians`, `technician_skills`, `technician_service_areas`, `technician_terms_acceptances`, `technician_documents`, `technician_support_tickets` |
| `presence` | Server-validated presence state machine (Appendix A.1) & location states (A.2), eligibility gating (`APPROVED` + `ACTIVE` + accepted terms + initial GPS fix), renewable online sessions (`120 min` seeded), scheduled stale detection (`45s` seeded) & session expiry sweep, and immediate suspension listener | `technician_presence` |
| `tracking` | Authenticated, rate-limited browser GPS ingestion (`POST /api/technician/me/location`), coordinate/accuracy/timestamp/skew validation, duplicate & tiny-movement throttling, PostGIS `GEOGRAPHY(POINT, 4326)` append-only snapshots with GiST + latest indexes, offline rejection (`409`), and scheduled raw-snapshot retention purge | `technician_location_snapshots` |
| `dispatch` | Operating-hours gate, PostGIS eligibility, dense-urban waves (`0–1`, `1–2`, `2–3`, max `5 km`, `15s`), atomic acceptance | `dispatch_rounds`, `technician_offers` |
| `booking` | Customer addresses (PostGIS point + manual address), `service_requests` (`CREATED` -> `CANCELLED` pre-assignment in Phase 4) with immutable integer-paise visiting fee / commission / cancellation snapshots via `CommercialPolicyResolver`, private booking media storage (`service_request_media`), and off-hours operating check via `OperationalPolicyLookupService` | `customer_addresses`, `service_requests`, `service_request_media`, `jobs` *(Phase 5+)* |
| `quotation` | Versioned quotes & immutable commission snapshots | `quotes`, `quote_items` |
| `directpayment` | Cash/UPI dual confirmation, UTR-only UPI proof & mismatch disputes | `customer_payment_records` |
| `commissionledger` | Paise-exact labour-only commission accruals & audited adjustments | `commission_ledger_entries` |
| `weeklyremittance` | Weekly statements (Sun/Mon/Wed, `3-day` grace), UTR submissions, manual verification, admin-reviewed undisputed pause | `weekly_commission_statements`, `commission_remittances` |
| `warranty` | Workmanship warranty policies, coverage & claims | `warranties`, `warranty_claims` |
| `retention` | Coupons, atomic redemptions, referrals, repeat eligibility | `coupons`, `coupon_redemptions`, `referrals` |
| `admin` | Admin API facade, live map, technician summaries, overrides | *(delegates via module interfaces)* |
| `audit` | Append-only audit log for config, finance & sensitive reads | `audit_logs` |

### Operating Hours Gate & Dense-Urban Dispatch Architecture

- **Pilot scope & time zone (`FD-01`, `FD-02`, `FD-04`)**: Seeded for **Azad Nagar, Andheri West, Mumbai (`400053`)** in **`Asia/Kolkata` (IST)** with starting services **Electrician**, **Plumber**, and **Carpenter** (sub-services managed via Admin Dashboard).
- **Operating hours guardrail (`FD-02`)**: Seeded default **`09:00`–`21:00` IST** (admin-configurable).
  - Outside operating hours, `whatsapp` informs the customer of configured operating hours (in English, Hindi, or Marathi) and offers scheduling for the next opening time.
  - `dispatch` enforces a mandatory server-side operating-hours check and **never starts dispatch outside configured operating hours**.
- **Dense-urban progressive dispatch defaults (`FD-12`)**: Superseding Plan V2.0 §6.3's wider planning example, seeded waves are **`0–1 km`**, **`1–2 km`**, **`2–3 km`**, **maximum `5 km`**, with a **`15 second` offer window** per wave (all admin-configurable).

---

## 3. Consent-Based Live Location Tracking Flow

Live tracking is **portal-based only** (`FD-05`): browser geolocation (`navigator.geolocation.watchPosition`) requires HTTPS and explicit technician permission. It is best-effort while the portal tab is active and **does not** guarantee background tracking if the browser/OS suspends or closes the tab (native app evaluation is deferred to a later review).

- **Seeded admin-configurable tracking defaults (`FD-06`)**:
  - Waiting (online): update every **`30 seconds`**
  - En route: update every **`10 seconds`**
  - Staleness threshold: mark **`STALE` after `45 seconds`** without a fresh update
- **Visibility boundary (`FD-07`)**:
  - Customer sees **only the assigned technician, after acceptance**, via a short-lived booking-scoped tracking link.
  - Authorised Admin operational roles see **all online technicians** (with stale positions explicitly labelled `STALE (NOT LIVE)` and never misreported as `LIVE`).
- **Private object storage & Phase 3 architecture (`ADR-0008`)**:
  - Verification documents upload through a `PrivateObjectStorage` abstraction (`LocalFilesystemObjectStorage` for dev/test; S3/MinIO adapter for staging/prod) enforcing MIME allowlist (`image/jpeg`, `image/png`, `image/webp`, `application/pdf`), magic-byte signature verification, 5 MB cap, SHA-256 checksums, and non-public storage keys. Every admin download writes an `ADMIN_DOCUMENT_ACCESSED` entry in `audit_logs`.
  - See [`docs/adr/0008-technician-presence-location-and-private-storage.md`](adr/0008-technician-presence-location-and-private-storage.md) and [`docs/field-testing.md`](field-testing.md).

```mermaid
sequenceDiagram
    participant Tech as Technician Portal (HTTPS)
    participant API as Backend (tracking / presence)
    participant DB as PostgreSQL + PostGIS
    participant Admin as Admin Live Map (WSS)
    participant Cust as Customer Tracking Page (WSS)

    Tech->>API: POST /api/technician/me/online (consent granted)
    API->>DB: Validate APPROVED/ACTIVE + start online session
    loop Active portal & GPS permission granted (30s waiting / 10s en route)
        Tech->>API: POST /api/technician/me/location (lat, lon, accuracy, ts)
        API->>DB: Validate active session + append GEOGRAPHY(POINT, 4326) snapshot
        API-->>Admin: /topic/admin/live-operations (LIVE + timestamp + accuracy)
        opt Assigned active job (after acceptance only)
            API-->>Cust: /topic/booking/{id}/technician-location (assigned tech only)
        end
    end
    Note over API,Cust: No update for 45s (seeded configurable threshold) -> mark STALE & display LAST UPDATED.
    Tech->>API: POST /api/technician/me/offline (or job closed)
    API->>DB: Stop session & revoke customer tracking token
```

---

## 4. Direct Payment & Weekly Commission Architecture

In V2.0, QuickFix **does not** hold customer funds, operate an escrow/wallet, or receive customer-to-technician UPI gateway webhooks.

- **Seeded commercial policy defaults (`FD-08`, `FD-09`, `FD-14`)**:
  - Global commission default **`12%`** (`1200` bps), admin-validated allowed range **`5%`–`25%`** (`500`–`2500` bps), **no overrides at the start** (hierarchy supported for future admin configuration).
  - Commission basis: **labour only**; materials excluded; visiting fee excluded by default with per-service admin toggle kept.
  - Visiting fee: paid directly by customer to technician, shown before booking confirmation, non-commissionable by default; per-service amounts seeded as **placeholders for testing** and admin-configurable.
  - Cancellation fees: **disabled by default** (admin-configurable).
- **UPI proof rule (`FD-11`)**: For direct UPI payments, **UPI proof is the UTR only** (screenshots alone are never accepted as proof).
- **Weekly remittance cycle & overdue guardrail (`FD-10`)**:
  - Seeded configurable cycle: cut-off **Sunday**, statement **Monday**, due **Wednesday**, grace period **`3 days`**.
  - **Pause new offers ONLY after explicit admin review and ONLY if the balance is unpaid AND undisputed.** Disputed lines never trigger an offer pause.

```mermaid
flowchart LR
    Q["Quote Approved<br/>(Locks 12% seeded rate_bps & labour base)"]
    W["Work Completed"]
    P["Customer Pays Technician Directly<br/>(Cash or UPI)"]
    TR["Technician Reports Payment<br/>(amount, method; UTR only for UPI)"]
    CC["Customer Confirms via WhatsApp<br/>(YES or REPORT MISMATCH)"]
    DISP["Status: DISPUTED<br/>(Admin Alert; Never Auto-Paused)"]
    LED["Commission Ledger Accrual<br/>round(labour_paise * rate_bps / 10000)"]
    STMT["Weekly Statement<br/>(Cut-off Sun / Stmt Mon / Due Wed / 3d Grace)"]
    REM["Technician Remits to Official<br/>QuickFix Bank/UPI (UTR)"]
    VER["Finance Admin Manually Verifies<br/>Bank/UPI Credit & Reconciles"]
    OVR["Overdue Unpaid & Undisputed?<br/>Admin Review Before Pausing Offers"]

    Q --> W --> P --> TR --> CC
    CC -->|"Mismatch"| DISP
    CC -->|"Match (CUSTOMER_CONFIRMED)"| LED --> STMT --> REM --> VER
    STMT -.->|"Past Due + Grace"| OVR
```

---

## 5. Frontend Separation & Contract Strategy

| Application | Directory | Auth Boundary | Visibility Scope |
| --- | --- | --- | --- |
| Technician Portal | `frontend/technician-portal` | Technician session/credentials | Own profile, presence, GPS, offers, assigned jobs, own weekly dues |
| Admin Dashboard | `frontend/admin-dashboard` | Admin MFA + RBAC roles | Role-scoped operational, config, live map, financial & audit controls |
| Customer Tracking | `frontend/customer-tracking` | Short-lived signed URL token | Single assigned technician (after acceptance) & booking status only; expires on job close |

- Each application builds, tests, and deploys independently with separate environment variables and origins.
- Backend OpenAPI 3.1 contracts exported to `docs/api-contracts/openapi.json` generate TypeScript types (`src/api/generated.ts`) via `openapi-typescript` for all three frontends; neutral CSS variables live in `frontend/design-tokens/tokens.css`.
- Authentication architecture (channel-isolated `HttpOnly` cookies, Admin RFC 6238 TOTP MFA, SHA-256 refresh rotation with token-family reuse detection, SPA CSRF protection, account lockout, login rate limiting, and deny-by-default RBAC) is documented in [`docs/adr/0006-cookie-session-jwt-mfa-and-rbac-auth.md`](adr/0006-cookie-session-jwt-mfa-and-rbac-auth.md).

---

## 6. Database & Security Boundaries

- **System of record**: PostgreSQL + PostGIS with UUID primary keys, `TIMESTAMPTZ`, integer paise for all currency, and Flyway-only migrations.
- **Least-privilege DB roles**: Separate `migrator`, `app`, `readonly`, and `backup` roles.
- **Private network tier**: Database is never exposed to the public internet; TLS required for remote connections.
- **Confirmed RBAC matrix (`FD-13`, aligned with Plan V2.0 §9.4)**:
  - `SUPER_ADMIN`: Commission policies, cancellation policies, visiting fees, global configuration, roles, financial adjustments, and security settings (reason + audit required).
  - `FINANCE_ADMIN`: Remittance verification against official bank/UPI credits, weekly statements, direct-payment reconciliation, and authorised financial adjustments.
  - `OPERATIONS_ADMIN`: Technician onboarding/verification, skills/service zones, dispatch operations, live map, booking support, reassignments, and overdue-pause operational review.
  - `SUPPORT_AGENT`: Customer complaints, scoped customer/booking support, and warranty claim workflows (no bulk PII export, no financial/commission policy edits, no remittance verification).
  - *Optional / deferred role (Plan V2.0 §9.4)*: `READ_ONLY_ANALYST` (aggregated metrics only; no personal addresses or KYC documents; not required for initial pilot operations).
- **Privacy & logging**: No PII, phone numbers, UPI IDs, GPS coordinates, or credentials in application logs.

---

## 7. Development Environment, WhatsApp Tunnel & Pre-Pilot Guardrails

Per `FD-15`, `FD-16`, and [`docs/go-live-blockers.md`](go-live-blockers.md):

- **WhatsApp Cloud API development path**:
  - Use the **Meta Cloud API test phone number** and **allowlisted recipient list** during development, or `WHATSAPP_PROVIDER_MODE=fake` with `FakeWhatsAppProvider` + local-only admin simulator (`/api/admin/whatsapp/simulator/*`) for offline testing.
  - Expose `GET`/`POST /api/webhooks/whatsapp` through an **HTTPS development tunnel** (preserving constant-time `WHATSAPP_WEBHOOK_VERIFY_TOKEN` and HMAC-SHA256 `X-Hub-Signature-256` verification via `WHATSAPP_APP_SECRET`).
  - Supply **all Meta tokens, secrets, and IDs exclusively via environment variables** (failing fast on startup in `staging`/`production` or `meta` mode; never committed or logged). See [`docs/whatsapp-setup.md`](whatsapp-setup.md), [`docs/whatsapp-templates.md`](whatsapp-templates.md), and [`docs/adr/0009-whatsapp-webhook-outbox-and-conversation-engine.md`](adr/0009-whatsapp-webhook-outbox-and-conversation-engine.md).
- **Mandatory `TEST MODE` / `PLACEHOLDER` labelling**:
  - Company bank account & official UPI ID (`GB-01`), production domain (`GB-02`), CA/lawyer-reviewed legal agreements (`GB-03`), Meta Business verification (`GB-04`), live WhatsApp delivery verification (`GB-05`), and production map tile provider (`GB-06`) are currently **`NOT YET AVAILABLE`**.
  - Until each blocker is formally resolved in [`docs/go-live-blockers.md`](go-live-blockers.md):
    - Never process real money, real customer personal data, or real KYC documents.
    - Every UI screen, weekly statement, agreement prompt, tracking link banner, and outbound WhatsApp message depending on a blocked item **MUST** display a clear **`TEST MODE`** or **`PLACEHOLDER`** label.

---

## 8. Phase 5 Dispatch Engine, STOMP Real-Time & Signed Customer Tracking Architecture

Recorded in [`docs/adr/0010-dispatch-engine-atomic-acceptance-and-live-tracking.md`](adr/0010-dispatch-engine-atomic-acceptance-and-live-tracking.md) and benchmarked in [`docs/performance.md`](performance.md):

- **Dispatch lifecycle & worker safety**:
  - Confirmed `CREATED` bookings publish `BookingCreatedEvent`; `DispatchScheduler` triggers Wave 1 asynchronously after commit (<= 5s) when inside the admin-configured operating window (`09:00–21:00 IST`) and runs a multi-instance safe 2-second poll (`SELECT ... FOR UPDATE SKIP LOCKED` on `service_requests` and `dispatch_rounds`) so server restarts never lose pending requests or elapsed waves.
  - Eligibility (`TechnicianEligibilityEvaluator`) enforces all 9 Section 6.1 checks + `FD-18` (`allow_offers_without_fresh_gps` default `false`). Ranking (`TechnicianRankingStrategy`) uses PostGIS `ST_DWithin` / `ST_Distance` on `technician_presence_location_gix`, low-confidence `base_location` tie-breaking only when allowed, and reliability + fair-rotation tie-breakers.
  - Atomic single-winner acceptance (`DispatchEngineService.acceptOffer`) enforces strict parent->child lock ordering: a single conditional SQL `UPDATE service_requests ... WHERE assigned_technician_id IS NULL` wins the booking before updating `technician_offers` (eliminating concurrent PostgreSQL deadlocks), setting the winner `BUSY`, closing competing offers `LOST`, and issuing a single-booking tracking link.
  - Technician post-acceptance cancellation moves the booking to `REASSIGNING`, permanently excludes declined/expired/cancelled technicians, revokes prior tracking tokens, and opens an admin reliability review at `>= 3` cancellations in 7 days.
  - Exhausting all waves sets status to `NO_TECHNICIAN` (`FD-17`, no infinite loop), notifies the customer (who may reply `"retry"`), queues an admin alert, and supports audited manual assignment with a mandatory reason.
- **Real-time STOMP WebSockets & booking-scoped tracking tokens**:
  - Native STOMP over WebSocket at `/ws` exposes `/topic/admin/live-operations` (restricted to `SUPER_ADMIN` / `OPERATIONS_ADMIN`) and `/topic/booking/{id}/technician-location` (restricted to a valid, non-expired, non-revoked HMAC-SHA256 tracking token matching that exact booking ID). Unauthorised `SUBSCRIBE` attempts are rejected and persisted to `audit_logs` (`SECURITY_WEBSOCKET_ACCESS_DENIED`).
  - Tracking links (`TRACKING_BASE_URL/track/{signedToken}`) store only the SHA-256 hash in `customer_tracking_tokens` (revoked automatically on booking cancel/reassign/completion, excluded from `quickfix_readonly`), show only the assigned technician's first name and honest `LIVE`/`DEGRADED`/`STALE (NOT LIVE)`/`OFFLINE`/`UNAVAILABLE` wording (`FD-19`), and compute a conservative ETA range **only** when strictly `LIVE`.
  - Configurable Leaflet map tiles (`VITE_MAP_TILE_URL`, `VITE_MAP_ATTRIBUTION`, `VITE_MAP_TILE_API_KEY`) default to OpenStreetMap development tiles with required attribution until a production provider is selected (`GB-06`).
- **Local/test-only development tools (`@Profile({"local", "test"})`)**:
  - `POST /api/admin/dev/seed-pilot-technicians` (6 approved online synthetic technicians around Azad Nagar `19.1330, 72.8295`), `GET /api/admin/dev/outbox` (masked customer outbox viewer), and `scripts/simulate-technician-movement.ps1` (simulated GPS track poster reading credentials from environment variables). Bean registration is prohibited in `staging` and `production` (`DevToolsProfileIsolationTest`).
