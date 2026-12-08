# ADR-0005: Maven Wrapper (Java 21) and Independent Vite + React + TypeScript Frontends

- **Status**: Accepted
- **Date**: 2026-12-08
- **Plan Reference**: Plan V2.0, Sections 10.1, 10.2, 14, 15.1

## Context

Phase 1 requires reproducible, zero-drift builds and quality gates across the Java 21 Spring Boot modular monolith and three physically separate React + TypeScript frontend applications (`admin-dashboard`, `technician-portal`, `customer-tracking`), with shared OpenAPI contracts and zero shared privileged frontend code.

## Decision

1. **Backend build tool — Apache Maven 3.9 with committed Maven Wrapper (`mvnw` / `mvnw.cmd`)**:
   - Uses Spring Boot `3.4.5` targeting Java `21` (`<maven.compiler.release>21</maven.compiler.release>`).
   - Maps monorepo `database/migrations/*.sql` directly into `classpath:db/migration` during `process-resources` so Flyway runs from one single source of truth across local runs, Testcontainers, fat JARs, and Docker containers.
   - Enforces formatting and static quality in build and CI via **Spotless** (`palantir-java-format`, 4-space indentation matching `.editorconfig`), **Checkstyle**, and **ArchUnit** architectural tests.
2. **Frontend build tool — Independent Vite + React + TypeScript (`strict: true`) apps**:
   - Each of `frontend/admin-dashboard`, `frontend/technician-portal`, and `frontend/customer-tracking` owns its own `package.json`, `package-lock.json`, `tsconfig.json`, `vite.config.ts`, `eslint.config.js`, `.prettierrc`, Vitest + Testing Library test suite, and Nginx production Dockerfile.
   - Share **only** neutral CSS custom properties (`frontend/design-tokens/tokens.css`) and TypeScript API types generated from `docs/api-contracts/openapi.json` via `openapi-typescript`.

## Consequences

### Positive
- Zero global tool version drift across developer machines and GitHub Actions CI.
- Strict physical isolation between frontend dependency graphs, builds, routes, and deployments.
- Single source of truth for Flyway SQL migrations and OpenAPI contracts.

### Negative / Trade-offs
- Maintaining three separate `package.json` files requires updating shared dev dependencies in three places, which is an intentional trade-off for deployment and privilege isolation.
