# Docker Infrastructure

Local development and container build definitions (PostgreSQL + PostGIS, object storage emulator if needed, backend and separate frontend build Dockerfiles).

## Rules

- Database containers must bind only to local/private networks — never expose production databases to the public internet.
- Never bake `.env` files, secrets, or keys into container images.
- Keep separate container builds for `backend/spring-boot`, `frontend/technician-portal`, `frontend/admin-dashboard`, and `frontend/customer-tracking`.

## Status

Repository skeleton only. Docker Compose and Dockerfiles will be added in **Phase 1**.
