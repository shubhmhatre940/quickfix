# QuickFix Engineering Rules

This document defines mandatory engineering, architecture, security, quality, Git, and documentation standards for the QuickFix monorepo. Every contributor and every implementation phase must follow these rules strictly.

**Single Source of Truth**: [`docs/QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx`](QuickFix_Updated_Implementation_Technical_Business_Plan_v2.docx) together with the binding founder confirmations in [`docs/decision-register.md`](decision-register.md). Never invent business rules; if a specification is ambiguous or awaiting confirmation, record the assumption in [`docs/assumptions.md`](assumptions.md) or confirm with the founder before implementing.

---

## 0. Binding Founder Decisions & Configuration Rule

- **Read `docs/decision-register.md` First**: Every phase **MUST** read [`docs/decision-register.md`](decision-register.md) before designing schemas, APIs, UI screens, seed scripts, or tests.
- **Zero Hardcoded Decision Values**: No phase may hardcode any value from [`docs/decision-register.md`](decision-register.md) in backend or frontend code (including pilot locality/pincode, time zone, operating hours, supported languages, starting services, GPS intervals or staleness threshold, commission rates or allowed bounds, visiting fees, weekly remittance days or grace period, dispatch wave radii or offer windows, or cancellation fee toggles).
- **Admin-Configurable & Seeded Defaults**: Every value from [`docs/decision-register.md`](decision-register.md) **MUST** be admin-configurable (stored in versioned database configuration editable via the Admin Dashboard) and **seeded as the default**.
- **Pre-Pilot Safety & `TEST MODE` / `PLACEHOLDER` Labelling**: Every phase **MUST** check [`docs/go-live-blockers.md`](go-live-blockers.md). Until all go-live blockers are resolved, do **not** use real money, real customer personal data, or real KYC documents; mark every screen or message that depends on an unavailable item with a clear **`TEST MODE`** or **`PLACEHOLDER`** label; and load all WhatsApp/API tokens strictly from environment variables.

---

## 1. Backend Rules (`backend/spring-boot`)

- **Runtime & Framework**: Java 21, Spring Boot, **modular monolith** architecture.
- **High Cohesion, Low Coupling**: Each module under `com.quickfix.<module>` owns a single business capability and its persistence tables.
- **Module Communication**: Modules communicate exclusively through **public service interfaces or domain events**. A module must **never** import another module's repositories or reach directly into another module's database tables.
- **Strict Dependency Direction**:
  ```text
  controller -> application service -> domain -> repository / adapter
  ```
  Controllers must contain no business logic or SQL; domain rules must not depend on web controllers or external SDKs.
- **Dependency Injection**: **Constructor injection only**. Field injection (`@Autowired` on fields) is prohibited.
- **API Boundaries**: Always use explicit request/response **DTOs** at API boundaries. **Never expose JPA entities** directly in controller responses or accept them as controller inputs.
- **Input Validation**: Enforce Jakarta **Bean Validation** (`@Valid`, `@NotNull`, `@Size`, `@Pattern`, range checks, etc.) on all API inputs, webhook payloads, and configuration updates.
- **Consistent Error Handling**: Maintain a single global exception handler (`@RestControllerAdvice`) returning consistent, machine-readable error responses (without leaking stack traces, SQL errors, or internal identifiers).
- **OpenAPI Documentation**: Generate complete **OpenAPI** documentation for every REST endpoint and export the contract to `docs/api-contracts/` to drive frontend TypeScript code generation.
- **Concurrency & Idempotency**:
  - Protect critical state transitions (such as first-valid dispatch acceptance and coupon redemption) with database-level atomic conditional updates or transactional locking.
  - Process WhatsApp webhooks idempotently by persisting provider event IDs before handling.
  - Use a PostgreSQL transactional outbox with scheduled workers for outbound messaging, offer expiry, reminders, and weekly statements.

---

## 2. Database Rules (`database/`)

- **Engine**: **PostgreSQL + PostGIS**. PostgreSQL is the sole system of record; frontends never connect directly to the database.
- **Schema Changes**: All schema changes must go **only through versioned Flyway migrations** in `database/migrations/` (`V<version>__<description>.sql`). Never apply manual schema edits to shared environments and never modify already-applied migration files.
- **Primary Keys**: Use **UUID** identifiers for domain entities.
- **Timestamps**: Use **`TIMESTAMPTZ`** (UTC-aware) for all event and audit timestamps.
- **Currency & Monetary Integrity**: Store **ALL monetary values as integer paise** (`BIGINT` / `INTEGER`). **Never** use `FLOAT`, `REAL`, `DOUBLE PRECISION`, or Java `float`/`double` for money or commission calculations. Perform commission arithmetic in integer paise or `BigDecimal` with one documented rounding rule, and lock immutable snapshots at booking confirmation and quote approval.
- **Query Safety**: Use **parameterised queries only** (JPA/Spring Data/parameterised JDBC). Never concatenate untrusted input into SQL strings.
- **Geospatial Integrity**: Use PostGIS `GEOGRAPHY(POINT, 4326)` for point locations with `GIST` indexes, and keep current presence rows separate from append-only `technician_location_snapshots` (retaining coordinates, accuracy, source, and timestamp).
- **Least-Privilege Roles**: Provision separate database accounts for:
  1. Flyway migrations (DDL owner)
  2. Application runtime (minimum DML privileges on required tables)
  3. Read-only analytics
  4. Backup/restore operations
- **Network & Backup Security**: Keep the database private (never publicly reachable from the internet), require TLS for remote database connections, encrypt backups and sensitive KYC/customer fields, and verify backup restoration regularly.

---

## 3. Frontend Rules (`frontend/`)

- **Stack & Type Safety**: **React + TypeScript (`strict: true`)**. Disallow implicit `any` and unchecked unsafe casts.
- **Separate Applications**: Maintain physically and logically separate applications for:
  - `frontend/technician-portal`
  - `frontend/admin-dashboard`
  - `frontend/customer-tracking`
  Each application has its own build, routes, environment variables, authentication flow, and deployment artefact. Share only generated API contracts/types and neutral design tokens — **never** share privileged admin views or technician-only screens across apps.
- **Feature-Based Structure**: Organise code by domain feature under `src/features/<feature>/` matching Plan V2.0 Section 10.2.
- **Zero Client-Side Trust**: **Never trust privileged logic or role checks on the client.** Frontend role checks control UI presentation only; every endpoint and record permission is enforced by the backend.
- **Accessibility & Mobile-First**: Build accessible (semantic HTML, keyboard navigation, ARIA where needed, legible contrast) and mobile-first responsive UIs, especially for low-cost Android devices used by technicians and customers.
- **Contract-Driven API Types**: Generate TypeScript API types directly from the backend OpenAPI contract in `docs/api-contracts/`. Do not hand-maintain diverging DTO interfaces.
- **Honest Live-Tracking UX**: Display `LIVE` only when GPS updates are within the configured freshness threshold; otherwise prominently display `LAST UPDATED` / `LOCATION STALE` with timestamp and accuracy. Never fabricate live movement from stale data.

---

## 4. Security & Privacy Rules

- **Backend RBAC**: Enforce role-based access control for the four confirmed pilot admin roles (`SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`) plus `TECHNICIAN` and `CUSTOMER` (with optional/deferred `READ_ONLY_ANALYST` from Plan V2.0 §9.4 restricted to aggregated metrics) in the backend on **every** endpoint and record (preventing IDOR).
- **Authentication & Sessions**:
  - Separate authentication boundaries for technician portal and admin dashboard.
  - Require **MFA** for admin accounts.
  - Use secure, `HttpOnly`, `SameSite` cookies or strictly managed short-lived sessions; avoid storing long-lived privileged tokens in `localStorage`.
  - Hash passwords with **Argon2id** or **BCrypt** — never plaintext.
- **Zero Secrets in Code or Git**: Never commit `.env` files, API keys, Meta tokens, signing secrets, TLS private keys, KYC documents, or real personal data. Provide `.env.example` templates with placeholder values only.
- **Rate Limiting**: Apply server-side rate limiting on **login**, **OTP**, **GPS update**, **booking**, and **WhatsApp webhook** endpoints.
- **Transport & Web Security**: Require HTTPS/WSS in deployed environments; validate inputs, encode outputs, and enforce CSRF, CORS (per-app origins), XSS, and Meta webhook signature verification.
- **File Uploads & KYC**: Restrict file uploads by MIME type and size, store KYC documents and evidence in private object storage, and persist only protected references in PostgreSQL.
- **Sanitised Logging**: **Never log PII** (full phone numbers, customer addresses, KYC payloads), **UPI identifiers**, **GPS coordinates**, **passwords**, **OTPs**, or **auth tokens/credentials**.
- **Immutable Audit Trail**: Record every configuration change (catalogue, visiting fees, commission rules, cancellation/dispatch/warranty/remittance policies), financial adjustment, remittance verification, manual assignment, technician suspension/status change, and privileged read of sensitive data or the live operations map in `audit_logs` with actor, role, before/after state, reason, and timestamp.
- **Direct Payment Terminology Integrity**: Never label direct customer-to-technician cash/UPI payments as "gateway-verified", "escrow", or "wallet". Distinguish technician-reported, customer-confirmed, disputed, and admin-reconciled states accurately.

---

## 5. Code Quality & Verification Rules

- **Automated Testing Pyramid**:
  - **Unit tests** for domain rules, state transitions, policy precedence, and paise-exact commission/rounding math.
  - **Integration tests** using **Testcontainers with PostGIS** verifying Flyway migrations, geospatial queries, RBAC enforcement, API contracts, and audit logging.
  - **Concurrency tests** for critical race conditions (simultaneous technician offer acceptance, atomic coupon redemption, concurrent remittance verification).
- **Formatting & Linting**:
  - Java: **Spotless** and **Checkstyle** configured and enforced in local checks and CI.
  - TypeScript/React: **ESLint** and **Prettier** configured and enforced in local checks and CI.
- **Continuous Integration**: GitHub Actions (`.github/workflows/ci.yml`) must build, lint, and test every application (`backend/spring-boot`, `frontend/technician-portal`, `frontend/admin-dashboard`, `frontend/customer-tracking`, and `database/migrations`).
- **Clean Code Craftsmanship**:
  - Meaningful, domain-aligned names.
  - Small, focused functions and classes with single responsibility.
  - **No dead code** (unused imports, commented-out blocks, unreachable branches).
  - **No untracked `TODO` comments**: every `TODO` must reference a tracked phase, issue, or entry in `docs/assumptions.md` (e.g., `TODO(Phase-5): ...`).
- **Module Documentation**: Every backend module, frontend app, and infrastructure/database area must maintain a concise `README.md` documenting its responsibility, owned data, and boundaries.

---

## 6. Documentation & ADR Rules

- Update [`docs/architecture.md`](architecture.md) whenever module boundaries, data flows, external integrations, or deployment topology change.
- Add an **Architecture Decision Record (ADR)** in [`docs/adr/`](adr/README.md) for every significant architectural, security, data, or tooling decision (using `docs/adr/0000-template.md`).
- Keep [`docs/assumptions.md`](assumptions.md), [`docs/decision-register.md`](decision-register.md), and [`docs/go-live-blockers.md`](go-live-blockers.md) up to date; never alter a `CONFIRMED` founder decision without explicit founder sign-off.

---

## 7. Git Workflow & Phase Execution Rules

### Git Workflow
- **`main` stability**: `main` is always stable and releasable. Never push directly to `main`, never force-push, never rewrite history, and never delete tags.
- **Branches**: Create `phase/<number>-<short-slug>` from `main` for each phase (e.g., `phase/1-foundation`), or `fix/<slug>`, `feat/<slug>`, `chore/<slug>` for targeted changes.
- **Small, atomic commits**: Commit one logical change per commit, only after relevant formatters, linters, and tests pass. Never commit failing or half-finished code.
- **Conventional Commits**: Use prefixes `feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `build`, `ci`, `perf`, `security`.
  - Subject line: max **72 characters** (e.g., `feat(catalogue): add effective-dated visit fee configuration`).
  - Body: explain *why* when the change is not self-evident.
- **Phase completion (subject to the Approval Gate below)**:
  1. Update `CHANGELOG.md`.
  2. Verify build, formatters, linters, and tests, then push the phase branch and **STOP** — do **not** merge into `main` and do **not** create tags yet.
  3. Only after the founder replies with the exact words `"APPROVED, merge <branch or phase>"`: merge into `main` with a merge commit (`git merge --no-ff`), push `main`, and create and push the annotated tag `phase-<number>-complete`.
  4. If a command fails because of authentication, network, or Docker, stop immediately and show the founder the exact error — never attempt to bypass or work around it.

### Approval Gate (Binding)
1. At the end of every phase, fix, or feature branch: verify build, lint, and tests, push the branch, then **STOP** and give the founder the report. Do **NOT** merge into `main` and do **NOT** create tags.
2. Merging and tagging happen **only** after the founder replies with the exact words **`APPROVED, merge <branch or phase>`**. Until then, `main` stays untouched.
3. If the founder asks for changes, make them as new commits on the same branch, push, and stop again.
4. Never push directly to `main`, never force-push, never rewrite history, and never delete tags.
5. Before reporting, report the **GitHub Actions** result for the branch, or tell the founder to check it if it cannot be seen.
6. If a command fails because of authentication, network, or Docker, stop and show the founder the exact error. Do not work around it.
7. Do not assign the `READ_ONLY_ANALYST` role to any seeded or real account unless the founder explicitly asks.
8. Never print, log, or commit secrets, tokens, passwords, or full phone numbers.
9. Every phase report must end with: **manual tasks for the founder**, **exact commands to run and test it**, and the **assumptions made**.

### Phase Working Method
1. Read [`docs/decision-register.md`](decision-register.md) and [`docs/go-live-blockers.md`](go-live-blockers.md) first so every binding value is seeded as an admin-configurable default (never hardcoded) and pre-pilot guardrails are respected.
2. Write a short phase plan in `docs/phases/phase-<n>.md` before implementing.
3. Verify by running the build, formatters, linters, and automated tests; fix all failures before reporting.
4. Push the branch, check GitHub Actions, and stop (do not merge or tag until explicitly approved via `"APPROVED, merge <branch or phase>"`).
5. Deliver a concise phase report covering what was built and test results, ending with: manual tasks for the founder, exact commands to run and test it, and the assumptions made.
6. Stop at phase completion; do not start the next phase until explicitly instructed.
