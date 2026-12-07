# API Contracts (OpenAPI)

Stores versioned OpenAPI specifications exported from `backend/spring-boot`.

## Workflow

1. Every backend controller endpoint exposes OpenAPI annotations and strict DTO request/response schemas (never JPA entities).
2. Backend build/tests export the generated OpenAPI specification here (e.g., `openapi.json` / `openapi.yaml`).
3. Each frontend application (`technician-portal`, `admin-dashboard`, `customer-tracking`) generates its TypeScript API types from this contract so frontend and backend stay strictly aligned.

## Status

No exported contracts yet. OpenAPI generation will be wired in **Phase 1**.
