# `whatsapp` Module

## Responsibility

Integrates with the Meta WhatsApp Business Platform / Cloud API: verifies webhook subscriptions and signatures, persists provider event IDs idempotently, resolves sender roles from registered phone numbers, drives the customer booking conversation, and dispatches outbound notifications via a transactional outbox.

## Owned Data

- `conversations`
- `webhook_events`

## Boundaries

- Reads active menus from `catalogue` and `pricing` via their service interfaces; does not calculate commission or mutate dispatch/payment tables directly.
- Paginates interactive buttons/lists within Meta Cloud API limits.

## Planned Phase

Phase 4 (WhatsApp customer journey), with notifications extended in Phases 5–8.
