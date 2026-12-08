# QuickFix Software Requirements Specification (Index)

The authoritative Software Requirements Specification and business blueprint consists of:

1. [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx) (**Version 2.0, 7 December 2026**) — baseline technical and business plan.
2. [`docs/decision-register.md`](decision-register.md) (**Phase 0, confirmed 2026-12-08**) — **binding founder decisions** that confirm or override illustrative planning defaults in Plan V2.0. Every value must be admin-configurable and seeded as the default (never hardcoded).
3. [`docs/go-live-blockers.md`](go-live-blockers.md) — `NOT YET AVAILABLE` external blockers and mandatory `TEST MODE` / `PLACEHOLDER` development guardrails.

---

## Binding Founder Requirements & Plan V2.0 Overrides

Where Plan V2.0 contained open questions (§18.1) or illustrative planning numbers, the following confirmed requirements from [`docs/decision-register.md`](decision-register.md) govern implementation:

| Area | Binding Requirement (Seeded Admin-Configurable Default) | Plan V2.0 Alignment / Override |
| --- | --- | --- |
| **Pilot Locality & Time Zone** (`FD-01`) | Azad Nagar, Andheri West, Mumbai — verified PIN code **`400053`** (India Post); time zone **`Asia/Kolkata` (IST)**. | Resolves open decision §18.1. |
| **Operating Hours & Off-Hours Rule** (`FD-02`) | **`09:00`–`21:00` IST**, admin-configurable. Outside operating hours, the WhatsApp bot states operating hours and offers scheduling for the next opening time. **Never start dispatch outside operating hours.** | Resolves open decision §18.1 and adds binding dispatch gate. |
| **Languages** (`FD-03`) | **English, Hindi, Marathi** (`en`, `hi`, `mr`). | Confirms §16.1 as binding across customer messaging and dynamic catalogue labels. |
| **Starting Services** (`FD-04`) | **Electrician, Plumber, Carpenter** (sub-services added dynamically via Admin Dashboard). | Resolves §18.1 initial service list. |
| **Live Tracking & GPS Intervals** (`FD-05`, `FD-06`, `FD-07`) | **Portal-based only** (no guaranteed background tracking; native app is a later review). GPS update interval: **10 seconds en route**, **30 seconds waiting**; marked **`STALE` after 45 seconds**. Customer sees **only the assigned technician, after acceptance**; admin sees all online technicians. | Refines §4.3 (20–30s / 5–10s ranges) to exact seeded defaults `30s` / `10s` / `45s`. |
| **Commission Policy** (`FD-08`) | Global default **`12%`** (`1200` bps), allowed admin range **`5%`–`25%`** (`500`–`2500` bps), **no overrides at the start**. Basis: **labour only**; materials and visiting fee excluded (per-service admin toggle kept for visiting fee). | **Overrides** Plan V2.0 §2.3 & §18.1 illustrative `15%` planning example and sets explicit `5%`–`25%` bounds. |
| **Visiting Fee** (`FD-09`) | Paid directly by customer to technician, displayed before booking confirmation, **not commissionable** by default (admin toggle kept). Per-service amounts are **placeholders for testing** and admin-configurable. | Confirms §2.4 & §18.1; prohibits hardcoded final prices. |
| **Weekly Commission Cycle & Overdue Rule** (`FD-10`) | Cut-off **Sunday**, statement **Monday**, due **Wednesday** (all admin-configurable). **Grace period: `3 days`**. **Pause new offers ONLY after admin review and ONLY if the amount is unpaid AND undisputed.** | Resolves open §18.1 grace period and establishes strict manual-review & undisputed-only enforcement rule. |
| **Direct Payment Confirmation & UPI Proof** (`FD-11`) | Technician reports Cash/UPI received; customer independently confirms on WhatsApp; mismatch becomes **`DISPUTED`**. **UPI proof is the UTR only** (screenshots alone are never accepted). | Tightens §8.1 / §18.1: UTR is required as sole UPI proof. |
| **Dense Urban Dispatch Defaults** (`FD-12`) | Waves at **`0–1 km`**, **`1–2 km`**, **`2–3 km`**, maximum **`5 km`**, **`15 second` offer window** (all admin-configurable). | **Overrides** Plan V2.0 §6.3 illustrative `0–2`, `2–4`, `4–7`, `7–10`, max `15 km` waves for dense urban Mumbai. |
| **Admin Roles** (`FD-13`) | Four confirmed operational roles: **Super Admin** (commission, cancellation, fees), **Finance Admin** (remittance verification), **Operations Admin** (technicians, dispatch), **Support Agent** (complaints). | Confirms core §9.4 roles; Plan V2.0 `READ_ONLY_ANALYST` is treated as optional/deferred non-privileged analytics role. |
| **Cancellation Fees** (`FD-14`) | **Disabled by default** (policy engine still admin-configurable). | Confirms §2.6 default. |
| **Pre-Pilot Test Mode & WhatsApp Dev** (`FD-15`, `FD-16`) | Company bank/UPI, domain name, legal agreements (CA & lawyer), and Meta Business verification are **`NOT YET AVAILABLE`** ([`docs/go-live-blockers.md`](go-live-blockers.md)). No real money, real customer data, or real KYC documents. Mark every dependent screen/message with **`TEST MODE`** or **`PLACEHOLDER`**. WhatsApp dev uses Meta Cloud API test phone number + recipient list + HTTPS webhook tunnel; tokens in env vars only. | Binding pre-pilot safety and development workflow constraints. |

---

## Traceability Map

| Requirement Domain | Plan V2.0 Section | Target Modules / Apps | Target Phases |
| --- | --- | --- | --- |
| Vision, V2.0 Channels & Out-of-Scope Boundaries | §1 | All apps & backend modules | All |
| Commercial Rules (Dynamic Catalogue, Commission, Visit Fees, Cancellation) | §2, §5, `FD-04`, `FD-08`, `FD-09`, `FD-14` | `catalogue`, `pricing`, `admin`, `admin-dashboard` | Phase 2 |
| User Journeys, Languages & Operating Hours | §3, `FD-01`–`FD-03` | `whatsapp`, `technician`, `presence`, `booking`, `admin` | Phases 2–6 |
| Technician Portal & Consent-Based Live Tracking | §4, Appendix A.1–A.2, `FD-05`–`FD-07` | `technician`, `presence`, `tracking`, `technician-portal`, `customer-tracking` | Phases 3 & 5 |
| Dense Urban Matching, Ranking, Waves & Atomic Assignment | §6, `FD-02`, `FD-12` | `dispatch`, `tracking`, `presence`, `booking` | Phase 5 |
| Booking, Versioned Quotation, Arrival OTP & Job Lifecycle | §7 | `booking`, `quotation` | Phases 4–6 |
| Direct Cash/UPI Payment & Weekly Commission Collection | §8, Appendix A.3–A.5, `FD-10`, `FD-11` | `directpayment`, `commissionledger`, `weeklyremittance` | Phase 7 |
| Admin Dashboard Modules & RBAC Roles | §9, `FD-13` | `identity`, `admin`, `audit`, `admin-dashboard` | Phases 1–8 |
| System Architecture, Modular Monolith & Separate Frontends | §10 | Whole monorepo | Phases 1–9 |
| Database Schema, PostGIS & Integrity Rules | §11 | `database/migrations/` | Phases 1–8 |
| REST APIs, WebSockets & Meta WhatsApp Webhook | §12, `FD-16` | `backend/spring-boot`, `docs/api-contracts/` | Phases 1–8 |
| Application Security, Database Protection & Location Privacy | §13, `FD-15` | `identity`, `audit`, `tracking`, `infrastructure/` | Phases 1–9 |
| Non-Functional Requirements (Latency, Staleness, Accuracy, Security) | §14, `FD-06` | Backend, PostGIS, WebSocket, CI | Phases 1–9 |
| Acceptance Criteria & Field Testing | §16, `FD-03` | Automated test suites & field pilot tests | Phases 1–9 |
| Pilot KPIs, Daily Playbook, Founder Decisions & Go-Live Blockers | §17, §18, `FD-01`–`FD-16` | `docs/decision-register.md`, `docs/go-live-blockers.md`, `docs/assumptions.md`, `admin-dashboard` | Phases 0, 8, 9 |
