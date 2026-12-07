# QuickFix Assumptions & Pending Decisions Register

Per engineering governance, business rules are **never invented** when something is unclear or missing from [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx). Every technical or operational assumption is documented here, alongside all founder business decisions awaiting sign-off.

---

## Section A — Repository & Engineering Assumptions (Initialisation: Steps 1–3)

| ID | Area | Assumption Made | Rationale / Plan Reference | Status |
| --- | --- | --- | --- | --- |
| A-001 | Git remote URL | Configured `origin` remote as `https://github.com/shubhmhatre940/quickfix.git` derived from the provided GitHub profile (`https://github.com/shubhmhatre940`) and required monorepo name (`quickfix`). | Step 1 specifies monorepo name `quickfix` and the user supplied their GitHub profile URL. Update via `git remote set-url origin <url>` if a different repository name is used. | Pending founder verification |
| A-002 | Customer tracking path | Created `frontend/customer-tracking/` (hyphenated) instead of `frontend/customertracking`. | Matches Plan V2.0 Section 10.2 (`customer-tracking/`); the prompt text appeared to drop the hyphen across a line wrap. | Adopted (Plan V2.0 §10.2) |
| A-003 | License placeholder | Added a proprietary "All Rights Reserved" placeholder in `LICENSE`. | Plan V2.0 is marked confidential/proprietary for pilot operations; legal counsel/founders will replace `LICENSE` before external distribution. | Pending legal/founder review |
| A-004 | Backend build tool | Deferred choosing Maven vs. Gradle until Phase 1 so zero build/application code is committed during Step 1–3. `.github/workflows/ci.yml` detects either `pom.xml` or `build.gradle*`. | Final instruction prohibits writing application code during repository initialisation; choice will be recorded in a Phase 1 ADR. | Deferred to Phase 1 |
| A-005 | Frontend tooling & dev ports | `.env.example` templates assume Vite (`VITE_*` prefix) and local dev ports `5173` (technician portal), `5174` (admin dashboard), `5175` (customer tracking), and `8080` (backend). | Standard React + TypeScript setup with isolated per-app origins per Plan V2.0 §10.2; finalised via ADR in Phase 1. | Deferred to Phase 1 |
| A-006 | Module documentation files | Placed concise `README.md` files inside each of the 17 backend module packages under `backend/spring-boot/src/main/java/com/quickfix/<module>/` and `.gitkeep` inside empty frontend `src/features/<feature>/` folders. | Satisfies Step 3 ("every module has a short README") and ensures Git tracks the complete Section 10.2 directory tree without adding application code; Java compilers, Spotless, and Checkstyle ignore `.md` files. | Adopted |
| A-007 | Commission rounding & policy defaults | Did **not** hardcode commission percentages, rounding mode, weekly cut-off days, or cancellation fees. Proposed planning defaults in Plan V2.0 (e.g., 15% test default, labour-only base, non-commissionable visit fee, 45s en-route staleness, 2h online session) will be stored as admin-configurable versioned policies once confirmed. | Plan V2.0 §§2.3–2.6, 8.2, 18.1 and Appendix A.5 require admin-configurable rules and founder confirmation. | Pending Phase 0 / Founder confirmation |

---

## Section B — Founder Business Decisions Pending Confirmation (Plan V2.0, Section 18.1)

These commercial and operational rules come directly from Section 18.1 of the V2.0 plan and must be confirmed by the founder before pilot go-live (Phase 0 / before locking production seed defaults):

| ID | Decision Topic | Plan V2.0 Recommended Default | Status |
| --- | --- | --- | --- |
| FD-01 | Technician live tracking expectation | Portal sends location while active and permission is granted; no guaranteed closed-tab/background tracking. | Open (Confirm acceptable / native app later) |
| FD-02 | GPS update interval & staleness | 10–15 seconds while en route when portal is active; stale after 45 seconds. | Open |
| FD-03 | Customer location visibility | Admin sees online technicians; customer sees only the assigned technician after acceptance. | Open |
| FD-04 | Commission calculation basis | Approved labour only; materials excluded; visiting fee non-commissionable by default with per-service admin toggle. | Open |
| FD-05 | Initial commission percentage & scopes | Configurable global default (15% only as initial planning assumption) with category/service/technician/technician+service overrides. | Open |
| FD-06 | Weekly remittance cycle | Cut-off Sunday, statement published Monday, remittance due Wednesday (all admin-configurable). | Open |
| FD-07 | Customer payment confirmation | Technician reports cash/UPI; customer independently confirms in WhatsApp; mismatch creates `DISPUTED` record. | Open |
| FD-08 | UPI verification standard | Capture UTR/reference; admin manually compares against evidence; screenshot alone is never treated as verified. | Open |
| FD-09 | Overdue technician commission policy | Automated reminders, configured grace period, then pause new offers after disclosed overdue threshold and admin review. | Open (Choose grace period & threshold) |
| FD-10 | Visiting fee payer & treatment | Customer pays visiting fee directly to technician; displayed before booking confirmation; non-commissionable by default. | Open |
| FD-11 | Admin role authority | Super Admin controls commission, cancellation, and fee policies; Finance Admin verifies remittances; Operations Admin handles verification/dispatch. | Open |
| FD-12 | Pilot locality, operating hours & initial services | One compact locality first; verified supply recruited before customer marketing; admin sets coverage and hours. | Open (Provide pilot area & initial service list) |
| FD-13 | Paise rounding rule (Appendix A.5) | Single documented rounding mode (e.g., `HALF_UP` to nearest integer paise) for `round(commission_base_paise * rate_bps / 10000)`. | Open (Confirm prior to Phase 7) |
| FD-14 | CA / Legal compliance review (Plan V2.0 §§8.7, 13.4) | Technician agreement, GST/invoicing treatment for commission receivable, Indian privacy/consumer compliance, official QuickFix business bank/UPI account. | Open (Required before live pilot) |
