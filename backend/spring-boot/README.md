# QuickFix Backend (Spring Boot Modular Monolith)

Java 21 + Spring Boot modular monolith powering the QuickFix platform.

## Architecture

- **Package root**: `com.quickfix`
- **Dependency direction**: `controller` → `application service` → `domain` → `repository/adapter`
- **Module isolation**: Modules communicate exclusively through public service interfaces or domain events; never import another module's repositories or entities directly.
- **Persistence**: PostgreSQL + PostGIS via Flyway migrations (`database/migrations/`). All monetary values are stored in integer paise.
- **API contracts**: OpenAPI specs are generated from every controller and published to `docs/api-contracts/`.

## Domain Modules

| Module | Primary Responsibility |
| --- | --- |
| `identity` | Users, authentication, admin MFA, RBAC roles, sessions |
| `whatsapp` | Meta Cloud API webhook ingestion, idempotency, chatbot state, outbound outbox |
| `catalogue` | Dynamic service categories, services, sub-services, service areas |
| `pricing` | Versioned visiting fees, commission policies, cancellation/no-show policies |
| `technician` | Technician profiles, verification/KYC references, skills, service areas |
| `presence` | Technician online/offline sessions and availability state machine |
| `tracking` | Browser GPS ingestion, PostGIS snapshots, staleness checks, WebSocket push |
| `dispatch` | PostGIS matching, ranking, progressive offer waves, atomic assignment |
| `booking` | Service requests, addresses, job lifecycle, arrival OTP, cancellations |
| `quotation` | Itemised quote versions, customer approval, immutable commission snapshots |
| `directpayment` | Direct cash/UPI payment declarations, dual confirmation, mismatch disputes |
| `commissionledger` | Per-job paise-exact commission accrual, adjustments, running balances |
| `weeklyremittance` | Weekly commission statements, technician UTR submissions, manual verification |
| `warranty` | Eligible workmanship warranty policies, coverage records, claims |
| `retention` | Coupons, atomic redemptions, repeat-booking eligibility, referrals |
| `admin` | Admin API facade, live operations views, manual overrides, technician summaries |
| `audit` | Immutable audit log for config, financial, and sensitive-data access events |

## Status

**Phase 1 foundation complete**: Maven Wrapper (`mvnw` / `mvnw.cmd`), Java 21, Spring Boot `3.4.5`, Flyway V1 (`database/migrations/V1__foundation_schema.sql`), ArchUnit architectural enforcement, Spotless + Checkstyle, Admin (password + TOTP MFA) & Technician auth, RBAC, audit logging, JSON PII redaction, OpenAPI 3.1 export (`docs/api-contracts/openapi.json`), and Testcontainers PostGIS integration tests.

### Quick Verify

```bash
./mvnw spotless:check checkstyle:check verify
```
