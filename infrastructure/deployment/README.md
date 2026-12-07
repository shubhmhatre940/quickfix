# Deployment Infrastructure

Environment deployment manifests, reverse-proxy / HTTPS configurations, database backup/restore scripts, and operational runbooks.

## Rules

- Enforce HTTPS across all public web apps, REST APIs, WebSockets, and WhatsApp webhooks.
- Keep `technician-portal`, `admin-dashboard`, and `customer-tracking` as distinct deployment artefacts with isolated origins/routes and environment variables.
- Store all credentials and signing keys in the host secret manager or server environment — never in Git.
- Include automated encrypted database backups and regular restore verification (hardened in Phase 9).

## Status

Repository skeleton only. Deployment configurations and runbooks will be introduced in **Phase 1** and hardened in **Phase 9**.
