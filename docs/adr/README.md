# Architecture Decision Records (ADRs)

Every significant architectural, security, data-modelling, or tooling decision in QuickFix is recorded here using [`0000-template.md`](0000-template.md).

## Index

| ADR | Title | Status |
| --- | --- | --- |
| [0001](0001-monorepo-and-modular-monolith.md) | Single Monorepo, Spring Boot Modular Monolith, and Separate Frontend Apps | Accepted |
| [0002](0002-postgresql-postgis-paise-and-flyway.md) | PostgreSQL + PostGIS, Integer Paise Currency, and Flyway-Only Migrations | Accepted |
| [0003](0003-direct-payment-and-weekly-commission-ledger.md) | Direct Customer-to-Technician Payment and Weekly Commission Ledger | Accepted |
| [0004](0004-browser-geolocation-live-tracking.md) | Consent-Based Browser Geolocation Live Tracking with Explicit Staleness | Accepted |
| [0005](0005-maven-and-vite-build-tooling.md) | Maven Wrapper (Java 21) and Independent Vite + React + TypeScript Frontends | Accepted |
| [0006](0006-cookie-session-jwt-mfa-and-rbac-auth.md) | Channel-Isolated Cookie Auth, Admin TOTP MFA, Refresh Rotation, and Deny-by-Default RBAC | Accepted |
| [0007](0007-versioned-config-and-catalogue-caching.md) | Append-Only Effective-Dated Configuration, Policy Resolution, and Catalogue Cache Invalidation | Accepted |
| [0008](0008-technician-presence-location-and-private-storage.md) | Technician Presence State Machine, Browser GPS Ingestion & Private Document Storage | Accepted |
| [0009](0009-whatsapp-webhook-outbox-and-conversation-engine.md) | WhatsApp Webhook Security, Idempotent Async Pipeline, Transactional Outbox & Conversation Engine | Accepted |
| [0010](0010-dispatch-engine-atomic-acceptance-and-live-tracking.md) | Dispatch Engine, Atomic First-Valid Acceptance, Signed Tracking Tokens & Real-Time WebSockets | Accepted |
