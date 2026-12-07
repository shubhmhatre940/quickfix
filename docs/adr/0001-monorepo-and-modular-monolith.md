# ADR-0001: Single Monorepo, Spring Boot Modular Monolith, and Separate Frontend Apps

- **Status**: Accepted
- **Date**: 2026-12-07
- **Plan Reference**: Plan V2.0, Document Control, Sections 9.1, 10, 10.1, 10.2, 10.3, 14

## Context

QuickFix V2.0 serves three distinct user groups across WhatsApp, a technician web portal, a customer tracking page, and an admin dashboard. The system requires strong modularity (low coupling, high cohesion), strict privilege separation between technician and admin interfaces, and operational simplicity for a lean engineering team launching a single-locality pilot.

## Decision

1. **Single monorepo (`quickfix`)**: Hold backend, all three frontends, Flyway migrations, docs, and infrastructure in one repository so cross-cutting changes, OpenAPI contracts, and phased releases remain atomic and traceable.
2. **Java 21 + Spring Boot modular monolith**: Organise `backend/spring-boot` into 17 explicit domain modules under `com.quickfix.*`. Enforce strict module ownership (`controller -> application service -> domain -> repository/adapter`), prohibit cross-module repository imports, and communicate across modules only via public service interfaces or domain events. Avoid premature microservices.
3. **Separate React + TypeScript (strict) frontend applications**: Maintain physically separate applications under `frontend/technician-portal`, `frontend/admin-dashboard`, and `frontend/customer-tracking`, each with its own build, environment variables, route namespace, auth boundary, and deployment artefact. Share only generated OpenAPI types and neutral design tokens.

## Consequences

### Positive
- Atomic transactional guarantees across dispatch, booking, quotation, and commission ledger without distributed transaction overhead.
- Clear blast-radius and authentication isolation between technician portal, admin dashboard, and customer tracking views.
- Straightforward CI/CD and local onboarding while preserving extraction seams if a module later needs independent scaling.

### Negative / Trade-offs
- Discipline (and automated architectural/lint checks) is required to prevent shortcut cross-module imports inside the monolith.
- Three frontend apps require independent build/lint jobs in CI (handled by separate jobs in `.github/workflows/ci.yml`).
