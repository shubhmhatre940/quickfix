# `whatsapp` Module

## Responsibility

Integrates with the Meta WhatsApp Business Platform / Cloud API: verifies webhook subscriptions and signatures, persists provider event IDs idempotently, resolves sender roles from registered phone numbers, drives the customer booking conversation, resolves configured Meta template names (`WhatsAppTemplateResolver`), and dispatches outbound notifications via a transactional outbox.

## Owned Data

- `conversations`
- `webhook_events`

## Exported Interfaces (`com.quickfix.whatsapp.api`)

- `WhatsAppTemplateKey` — logical keys for all transactional `UTILITY` templates documented in `docs/whatsapp-templates.md`.
- `WhatsAppTemplateResolver` — resolves configured Meta template names from `quickfix.whatsapp.templates.*` (`WHATSAPP_TPL_*` environment variables) and supported language codes (`en`, `hi`, `mr`), so template renames require zero code changes.

## Boundaries

- Reads active menus from `catalogue` and `pricing` via their service interfaces; does not calculate commission or mutate dispatch/payment tables directly.
- Paginates interactive buttons/lists within Meta Cloud API limits.

## Implementation Status

- Template catalogue (`docs/whatsapp-templates.md`) and configuration-backed `WhatsAppTemplateResolver` implemented.
- Webhook ingestion, customer conversation flow, and transactional outbox scheduled for Phase 4 (extended in Phases 5–8).
