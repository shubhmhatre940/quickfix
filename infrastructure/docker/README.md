# Docker Infrastructure

Local development and container build definitions (PostgreSQL + PostGIS, object storage emulator if needed, backend and separate frontend build Dockerfiles).

## Rules

- Database containers must bind only to local/private networks — never expose production databases to the public internet.
- Never bake `.env` files, secrets, or keys into container images.
- Keep separate container builds for `backend/spring-boot`, `frontend/technician-portal`, `frontend/admin-dashboard`, and `frontend/customer-tracking`.

## Status

**Phase 1 complete**:
- `docker-compose.yml`: Local PostgreSQL 16 + PostGIS 3.4 bound strictly to `127.0.0.1:5432`, auto-running `database/roles.sql` on init, plus optional `--profile apps` container services.
- `backend.Dockerfile`, `admin-dashboard.Dockerfile`, `technician-portal.Dockerfile`, `customer-tracking.Dockerfile`: Multi-stage non-root production container builds with hardened Nginx SPA headers (`nginx-spa.conf`).
