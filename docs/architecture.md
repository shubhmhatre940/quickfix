# QuickFix System Architecture (V2.0)

This document captures the technical architecture of QuickFix derived from [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx). It must be kept updated as each phase is implemented, with major decisions recorded in [`docs/adr/`](adr/README.md).

---

## 1. High-Level System Context

QuickFix uses a **Java 21 + Spring Boot modular monolith** backed by **PostgreSQL + PostGIS** and private object storage, serving four distinct user-facing channels:

```mermaid
flowchart TB
    subgraph Channels["Client & Messaging Channels"]
        WA["Customer Channel<br/>WhatsApp Business Chatbot"]
        TP["Technician Channel<br/>Responsive Web Portal (React + TS)"]
        CT["Customer Tracking Page<br/>Token-Scoped Web View (React + TS)"]
        AD["Admin Channel<br/>Separate Admin Dashboard (React + TS)"]
    end

    subgraph External["External Services"]
        META["Meta WhatsApp Cloud API"]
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

All backend code lives under `com.quickfix.*` in 17 cohesive domain modules (Plan V2.0, Section 10.2).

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
| `identity` | Auth, admin MFA, RBAC, sessions | `users`, `customers`, `technician_credentials` |
| `whatsapp` | Meta webhooks, idempotency, bot state, outbox | `conversations`, `webhook_events` |
| `catalogue` | Dynamic categories, services, service areas | `service_categories`, `services`, `service_areas` |
| `pricing` | Effective-dated visit fees, commission & cancellation policies | `service_fee_configs`, `commission_rules`, `cancellation_policies` |
| `technician` | Verification, skills, operating areas, KYC refs | `technicians`, `technician_skills`, `technician_service_areas` |
| `presence` | Online/offline sessions & availability states | `technician_presence` |
| `tracking` | Browser GPS ingestion, PostGIS snapshots, staleness, tokens | `technician_location_snapshots` |
| `dispatch` | PostGIS eligibility, ranking, waves, atomic acceptance | `dispatch_rounds`, `technician_offers` |
| `booking` | Requests, addresses, job lifecycle, arrival OTP | `customer_addresses`, `service_requests`, `jobs` |
| `quotation` | Versioned quotes & immutable commission snapshots | `quotes`, `quote_items` |
| `directpayment` | Cash/UPI dual confirmation & mismatch disputes | `customer_payment_records` |
| `commissionledger` | Paise-exact commission accruals & audited adjustments | `commission_ledger_entries` |
| `weeklyremittance` | Weekly statements, UTR submissions, manual verification | `weekly_commission_statements`, `commission_remittances` |
| `warranty` | Workmanship warranty policies, coverage & claims | `warranties`, `warranty_claims` |
| `retention` | Coupons, atomic redemptions, referrals, repeat eligibility | `coupons`, `coupon_redemptions`, `referrals` |
| `admin` | Admin API facade, live map, technician summaries, overrides | *(delegates via module interfaces)* |
| `audit` | Append-only audit log for config, finance & sensitive reads | `audit_logs` |

---

## 3. Consent-Based Live Location Tracking Flow

Browser geolocation (`navigator.geolocation.watchPosition`) requires HTTPS and explicit technician permission. It is best-effort while the portal tab is active and **not** guaranteed background tracking if the browser/OS suspends or closes the tab.

```mermaid
sequenceDiagram
    participant Tech as Technician Portal (HTTPS)
    participant API as Backend (tracking / presence)
    participant DB as PostgreSQL + PostGIS
    participant Admin as Admin Live Map (WSS)
    participant Cust as Customer Tracking Page (WSS)

    Tech->>API: POST /api/technician/me/online (consent granted)
    API->>DB: Validate APPROVED/ACTIVE + start online session
    loop Active portal & GPS permission granted
        Tech->>API: POST /api/technician/me/location (lat, lon, accuracy, ts)
        API->>DB: Validate active session + append GEOGRAPHY(POINT, 4326) snapshot
        API-->>Admin: /topic/admin/live-operations (LIVE + timestamp + accuracy)
        opt Assigned active job
            API-->>Cust: /topic/booking/{id}/technician-location (assigned tech only)
        end
    end
    Note over API,Cust: If no update within staleness threshold (e.g. 45s en route), mark STALE and show LAST UPDATED.
    Tech->>API: POST /api/technician/me/offline (or job closed)
    API->>DB: Stop session & revoke customer tracking token
```

---

## 4. Direct Payment & Weekly Commission Architecture

In V2.0, QuickFix **does not** hold customer funds, operate an escrow/wallet, or receive customer-to-technician UPI gateway webhooks.

```mermaid
flowchart LR
    Q["Quote Approved<br/>(Locks rate_bps & base snapshot)"]
    W["Work Completed"]
    P["Customer Pays Technician Directly<br/>(Cash or UPI)"]
    TR["Technician Reports Payment<br/>(amount, method, optional UTR)"]
    CC["Customer Confirms via WhatsApp<br/>(YES or REPORT MISMATCH)"]
    DISP["Status: DISPUTED<br/>(Admin Alert & Review)"]
    LED["Commission Ledger Accrual<br/>round(base_paise * rate_bps / 10000)"]
    STMT["Weekly Statement Generated<br/>(opening + accrued + adj - remitted)"]
    REM["Technician Remits to Official<br/>QuickFix Business Bank/UPI (UTR)"]
    VER["Finance Admin Manually Verifies<br/>Bank/UPI Credit & Reconciles"]

    Q --> W --> P --> TR --> CC
    CC -->|"Mismatch"| DISP
    CC -->|"Match (CUSTOMER_CONFIRMED)"| LED --> STMT --> REM --> VER
```

---

## 5. Frontend Separation & Contract Strategy

| Application | Directory | Auth Boundary | Visibility Scope |
| --- | --- | --- | --- |
| Technician Portal | `frontend/technician-portal` | Technician session/credentials | Own profile, presence, GPS, offers, assigned jobs, own weekly dues |
| Admin Dashboard | `frontend/admin-dashboard` | Admin MFA + RBAC roles | Role-scoped operational, config, live map, financial & audit controls |
| Customer Tracking | `frontend/customer-tracking` | Short-lived signed URL token | Single assigned technician & booking status only; expires on job close |

- Each application builds, tests, and deploys independently with separate environment variables and origins.
- Backend OpenAPI contracts exported to `docs/api-contracts/` generate TypeScript types for all three frontends.

---

## 6. Database & Security Boundaries

- **System of record**: PostgreSQL + PostGIS with UUID primary keys, `TIMESTAMPTZ`, integer paise for all currency, and Flyway-only migrations.
- **Least-privilege DB roles**: Separate `migrator`, `app`, `readonly`, and `backup` roles.
- **Private network tier**: Database is never exposed to the public internet; TLS required for remote connections.
- **RBAC matrix (Plan V2.0, Section 9.4)**:
  - `SUPER_ADMIN`: Full config, roles, commission/cancellation policies, financial adjustments, security settings.
  - `OPERATIONS_ADMIN`: Technician verification, service zones, dispatch, booking support, reassignments, complaints.
  - `FINANCE_ADMIN`: Direct payment review, weekly statements, remittance verification, authorised financial adjustments.
  - `SUPPORT_AGENT`: Scoped customer/booking support, complaints, warranty workflow (no bulk PII export or financial policy edits).
  - `READ_ONLY_ANALYST`: Aggregated metrics only (no personal addresses or KYC documents).
- **Privacy & logging**: No PII, phone numbers, UPI IDs, GPS coordinates, or credentials in application logs.
