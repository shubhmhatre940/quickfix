# QuickFix Assumptions & Pending Decisions Register

Per engineering governance, business rules are **never invented** when something is unclear or missing from [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx). Every technical or operational assumption is documented here, alongside all founder business decisions awaiting sign-off.

---

## Section A — Repository & Engineering Assumptions (Initialisation: Steps 1–3)

| ID | Area | Assumption Made | Rationale / Plan Reference | Status |
| --- | --- | --- | --- | --- |
| A-001 | Git remote URL | Configured `origin` remote as `https://github.com/shubhmhatre940/quickfix.git` derived from the provided GitHub profile (`https://github.com/shubhmhatre940`) and required monorepo name (`quickfix`). | Step 1 specifies monorepo name `quickfix` and the user supplied their GitHub profile URL. Update via `git remote set-url origin <url>` if a different repository name is used. | Pending founder verification |
| A-002 | Customer tracking path | Created `frontend/customer-tracking/` (hyphenated) instead of `frontend/customertracking`. | Matches Plan V2.0 Section 10.2 (`customer-tracking/`); the prompt text appeared to drop the hyphen across a line wrap. | Adopted (Plan V2.0 §10.2) |
| A-003 | License placeholder | Added a proprietary "All Rights Reserved" placeholder in `LICENSE`. | Plan V2.0 is marked confidential/proprietary for pilot operations; legal counsel/founders will replace `LICENSE` before external distribution. | Pending legal/founder review |
| A-004 | Backend build tool | Selected **Apache Maven 3.9 with committed Maven Wrapper (`mvnw` / `mvnw.cmd`)**, Spring Boot `3.4.5`, Java 21, Spotless (`palantir-java-format`), Checkstyle, ArchUnit, and Testcontainers PostGIS. Recorded in [`docs/adr/0005-maven-and-vite-build-tooling.md`](adr/0005-maven-and-vite-build-tooling.md). | Phase 1 foundation tooling decision. | **Resolved (ADR-0005)** |
| A-005 | Frontend tooling & dev ports | Selected independent **Vite + React 19 + TypeScript strict** applications on ports `5173` (technician portal), `5174` (admin dashboard), `5175` (customer tracking), and `8080` (backend), sharing only `frontend/design-tokens/tokens.css` and `openapi-typescript` generated types. Recorded in [`docs/adr/0005-maven-and-vite-build-tooling.md`](adr/0005-maven-and-vite-build-tooling.md). | Phase 1 foundation tooling decision. | **Resolved (ADR-0005)** |
| A-006 | Module documentation files | Placed concise `README.md` files inside each of the 17 backend module packages under `backend/spring-boot/src/main/java/com/quickfix/<module>/` and `.gitkeep` inside empty frontend `src/features/<feature>/` folders. | Satisfies Step 3 ("every module has a short README") and ensures Git tracks the complete Section 10.2 directory tree without adding application code; Java compilers, Spotless, and Checkstyle ignore `.md` files. | Adopted |
| A-007 | Commission rounding & policy defaults | Confirmed commercial and operational defaults (12% global commission with 5%–25% bounds, labour-only base, placeholder test visit fees, 10s/30s/45s GPS, dense-urban 0–1/1–2/2–3/5 km dispatch, Sun/Mon/Wed + 3-day grace weekly cycle, 09:00–21:00 IST operating hours, cancellation fees disabled) are now binding in [`docs/decision-register.md`](decision-register.md) and will be seeded as admin-configurable defaults (never hardcoded). Only the exact integer-paise rounding mode (`FD-13-TECH`) remains open for CA/founder confirmation prior to Phase 7. | Plan V2.0 Appendix A.5 & [`docs/decision-register.md`](decision-register.md). | Partially resolved (see `FD-13-TECH`) |
| A-008 | Spring Boot 3.5.16 & Trivy waiver expiry | Backend uses Spring Boot `3.5.16` with patched Tomcat (`10.1.59`), Jackson (`2.21.7`), Bouncy Castle (`1.85`), and PostgreSQL JDBC (`42.7.12`). Two non-reachable Spring Framework `6.2.19` CVEs (`CVE-2026-47884` XsltView, `CVE-2026-47890` SSE view) are scoped in `.trivyignore` with expiry `2027-03-01` pending a planned Spring Boot 4.x migration once all Jackson-dependent libraries (`jjwt`, `logstash-logback-encoder`) are verified on Jackson 3. | Phase 1 CI security scan verification. | Tracked (review before `2027-03-01`) |

---

## Section B — Founder Business Decisions Status (Plan V2.0, Section 18.1)

All core founder business decisions from Section 18.1 were confirmed on **2026-12-08** and recorded as binding in [`docs/decision-register.md`](decision-register.md). External pre-pilot blockers (`NOT YET AVAILABLE`) are tracked in [`docs/go-live-blockers.md`](go-live-blockers.md).

| ID | Topic | Current Disposition | Status |
| --- | --- | --- | --- |
| FD-01..FD-16 | All pilot locality (`Azad Nagar, Andheri West, Mumbai — 400053`, `Asia/Kolkata`), operating hours (`09:00–21:00 IST`), languages (`EN/HI/MR`), starting services, portal-only tracking (`10s`/`30s`/`45s`), commission (`12%`, `5%–25%`, labour-only), placeholder visit fees, weekly cycle (`Sun/Mon/Wed`, `3d` grace, admin-reviewed undisputed pause), UTR-only UPI proof, dense-urban dispatch (`0–1/1–2/2–3/max 5 km`, `15s`), 4 admin roles, cancellation fees disabled, test-mode guardrails, and WhatsApp test tunnel | Recorded as binding seeded admin-configurable defaults in [`docs/decision-register.md`](decision-register.md). | **CONFIRMED (2026-12-08)** |
| FD-13-TECH | Paise rounding rule (Plan V2.0 Appendix A.5) | Single documented rounding mode (e.g., `RoundingMode.HALF_UP` to nearest integer paise) for `round(commission_base_paise * rate_bps / 10000)`. | **Open (Confirm prior to Phase 7)** |
| GB-01..GB-04 | Official company bank account & UPI ID, production domain name, CA/lawyer legal agreements, and Meta Business verification | Tracked with mandatory `TEST MODE` / `PLACEHOLDER` development guardrails in [`docs/go-live-blockers.md`](go-live-blockers.md). | **NOT YET AVAILABLE (Go-Live Blocker)** |
