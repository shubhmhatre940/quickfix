# ADR-0007: Append-Only Effective-Dated Configuration, Policy Resolution, and Catalogue Cache Invalidation

- **Status**: Accepted
- **Date**: 2026-12-09
- **Plan Reference**: Plan V2.0, Sections 2.3–2.6, 5, 11.1, 12.2; `docs/decision-register.md` (`FD-01`–`FD-15`)

## Context

Phase 2 introduces dynamic admin configuration for service catalogue, per-service visiting fees, hierarchical commission rules, cancellation/no-show policies, dispatch settings, warranty policy, and weekly remittance policy. Historical bookings and quote snapshots must never be mutated when an admin changes a future rate or fee, WhatsApp bot menu reads must stay fast and fresh without backend redeploys, and local/test placeholder seed data must never contaminate staging or production databases.

## Decision

1. **Three isolated domain modules**:
   - `com.quickfix.catalogue`: owns `service_areas`, `service_categories`, `services`, `service_issue_types`, and `localised_labels` (including `translation_review_status`), exposing `CatalogueLookupService` and cached `BotCatalogueService` via `com.quickfix.catalogue.api`.
   - `com.quickfix.pricing`: owns append-only versioned `service_fee_configs`, `commission_rules`, and `cancellation_policies`, exposing `CommercialPolicyResolver` via `com.quickfix.pricing.api` (consulting `CatalogueLookupService` instead of importing `catalogue` repositories).
   - `com.quickfix.configpolicy`: owns append-only versioned `dispatch_policy_configs`, `warranty_policy_configs`, and `weekly_remittance_policy_configs`, enforcing mandatory change reasons, audit diffs, and optional second-approver workflow.
2. **Append-only effective-dated versioning**:
   - Commercial and operational policy updates never overwrite an existing row; every change appends a new row with incremented `version`, `effective_from`, mandatory `change_reason`, `changed_by`, optional `requires_second_approver`, and an immutable `audit_logs` before/after entry.
   - `CommercialPolicyResolver.resolve(serviceId, areaId, technicianId, isRepeatBooking, atTime)` resolves only `APPROVED` rows active at `atTime` (`effective_from <= atTime` and `(effective_to IS NULL OR effective_to > atTime)`) using exact Section 2.3 precedence (`TECHNICIAN_SERVICE` → `TECHNICIAN` → `SERVICE` → `CATEGORY` → `GLOBAL`).
3. **Short-lived bot catalogue cache with synchronous invalidation**:
   - Active catalogue queries (`BotCatalogueService`) cache paginated localised pages for a configurable short TTL (default 60 seconds, backed by injectable `Clock`) and invalidate synchronously on every admin category, service, issue, or translation mutation.
4. **Profile-scoped Flyway seed migration**:
   - `database/seed/R__phase2_seed_data.sql` is packaged into `classpath:db/seed` and included in `spring.flyway.locations` **only** under `local` and `test` profiles (`staging` and `production` load `classpath:db/migration` exclusively).
5. **Decoupled security access-denied auditing**:
   - `RestSecurityExceptionHandler` and `GlobalExceptionHandler` publish a `SecurityAccessDeniedEvent` in `com.quickfix.shared.security`, listened to by `com.quickfix.audit.application`, recording every `403` violation to `audit_logs` without introducing upward dependencies from `shared` to `audit`.

## Consequences

### Positive
- Guarantees immutable auditability and snapshot safety: future rate changes cannot rewrite historical quotes or bookings.
- Preserves strict modular monolith boundaries verified by ArchUnit.
- Guarantees zero test/placeholder seed leakage into staging or production environments.

### Negative / Trade-offs
- In-process catalogue cache is per-instance; horizontal multi-instance scaling in future phases should back cache invalidation with a shared cache or PostgreSQL `LISTEN/NOTIFY`.
