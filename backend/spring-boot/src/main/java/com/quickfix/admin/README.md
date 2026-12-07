# `admin` Module

## Responsibility

Exposes role-protected `/api/admin/**` REST endpoints and orchestrates cross-module operational views: overview KPIs, live operations map, manual request assignment with mandatory reason, and per-technician profile/job/financial summaries.

## Owned Data

- None directly; aggregates read/command operations across domain modules through their public service interfaces.

## Boundaries

- Never executes raw cross-module SQL or imports repositories from other modules.
- Enforces fine-grained RBAC (`SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`, `READ_ONLY_ANALYST`) server-side on every endpoint and records audit entries via `audit`.

## Planned Phase

Phases 2–8 (incrementally expanded alongside each operational capability).
