# QuickFix Software Requirements Specification (Index)

The authoritative, complete Software Requirements Specification and business blueprint is maintained in:

- [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx) (**Version 2.0, 7 December 2026**)

This index maps key requirement sections from the V2.0 plan to engineering deliverables so requirements stay traceable across all phases without duplicating or drifting from the single source of truth.

## Traceability Map

| Requirement Domain | Plan V2.0 Section | Target Modules / Apps | Target Phases |
| --- | --- | --- | --- |
| Vision, V2.0 Channels & Out-of-Scope Boundaries | §1 | All apps & backend modules | All |
| Commercial Rules (Dynamic Catalogue, Commission, Visit Fees, Cancellation) | §2, §5 | `catalogue`, `pricing`, `admin`, `admin-dashboard` | Phase 2 |
| User Journeys (Customer, Technician Onboarding & Daily Flow, Admin) | §3 | `whatsapp`, `technician`, `presence`, `booking`, `admin` | Phases 2–6 |
| Technician Portal & Consent-Based Live Tracking | §4, Appendix A.1–A.2 | `technician`, `presence`, `tracking`, `technician-portal`, `customer-tracking` | Phases 3 & 5 |
| Matching, Ranking, Progressive Waves & Atomic Assignment | §6 | `dispatch`, `tracking`, `presence`, `booking` | Phase 5 |
| Booking, Versioned Quotation, Arrival OTP & Job Lifecycle | §7 | `booking`, `quotation` | Phases 4–6 |
| Direct Cash/UPI Payment & Weekly Commission Collection | §8, Appendix A.3–A.5 | `directpayment`, `commissionledger`, `weeklyremittance` | Phase 7 |
| Admin Dashboard Modules & RBAC Roles | §9 | `identity`, `admin`, `audit`, `admin-dashboard` | Phases 1–8 |
| System Architecture, Modular Monolith & Separate Frontends | §10 | Whole monorepo | Phases 1–9 |
| Database Schema, PostGIS & Integrity Rules | §11 | `database/migrations/` | Phases 1–8 |
| REST APIs, WebSockets & Meta WhatsApp Webhook | §12 | `backend/spring-boot`, `docs/api-contracts/` | Phases 1–8 |
| Application Security, Database Protection & Location Privacy | §13 | `identity`, `audit`, `tracking`, `infrastructure/` | Phases 1–9 |
| Non-Functional Requirements (Latency, Staleness, Accuracy, Security) | §14 | Backend, PostGIS, WebSocket, CI | Phases 1–9 |
| Acceptance Criteria & Field Testing | §16 | Automated test suites & field pilot tests | Phases 1–9 |
| Pilot KPIs, Daily Playbook & Founder Decisions | §17, §18 | `docs/assumptions.md`, `admin-dashboard` | Phases 0, 8, 9 |
