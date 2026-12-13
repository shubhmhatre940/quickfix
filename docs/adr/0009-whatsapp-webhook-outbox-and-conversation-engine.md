# ADR-0009: WhatsApp Webhook Security, Idempotent Async Pipeline, Transactional Outbox & Conversation Engine

- **Status**: Accepted
- **Date**: 2026-12-13
- **Deciders**: QuickFix Engineering / Founder
- **References**: Plan V2.0 §§3.1, 5.3, 7, 12.4, 13; `docs/decision-register.md` (`FD-01`–`FD-04`, `FD-09`, `FD-14`–`FD-16`); `docs/go-live-blockers.md` (`GB-02`–`GB-04`).

---

## Context

QuickFix is WhatsApp-first for customers. The backend must expose a Meta WhatsApp Cloud API webhook that:
1. Verifies Meta subscriptions (`GET`) and signs every webhook delivery (`POST` `X-Hub-Signature-256`) without breaking deny-by-default authentication or CSRF protection on Admin/Technician cookie endpoints.
2. Acknowledges webhooks well under Meta's latency budget (`< 2s` p95), handles duplicate and out-of-order provider retries idempotently, and never loses outbound replies when Meta API calls fail transiently.
3. Keeps WhatsApp protocol parsing strictly decoupled from commercial pricing, catalogue management, and booking persistence.
4. Supports local and CI end-to-end testing without live Meta credentials while failing fast in `staging`/`production` if required Meta environment variables are missing.

## Decision

1. **Webhook Route Isolation**:
   - Permit only `GET /api/webhooks/whatsapp` and `POST /api/webhooks/whatsapp` without session cookies and exempt only `/api/webhooks/whatsapp` from browser CSRF token checks in `SecurityConfig`.
   - Protect `GET` with constant-time verification of `hub.mode=subscribe` and `WHATSAPP_WEBHOOK_VERIFY_TOKEN`; protect `POST` with constant-time HMAC-SHA256 verification of raw request bytes against `X-Hub-Signature-256` using `WHATSAPP_APP_SECRET`, plus sliding-window IP/sender rate limiting (`WebhookRateLimiter`).
   - All other unmapped routes remain `.anyRequest().denyAll()`.

2. **Persist-Before-Process Idempotency & Async Execution**:
   - During `POST /api/webhooks/whatsapp`, parse the Meta envelope and insert each event's `provider_event_id` into `webhook_events` (backed by a `UNIQUE` index) **before** returning `200 OK`. Duplicate event IDs return immediately without re-executing business logic.
   - Offload conversation processing to a dedicated Spring `TaskExecutor` (`whatsappWebhookExecutor`), with a configurable synchronous mode in the `test` profile for deterministic automated testing.
   - Tolerate out-of-order inbound events by comparing provider timestamps against `conversations.last_inbound_event_ts` and marking stale events `IGNORED_OUT_OF_ORDER`.

3. **Strict Role Resolution & Clean Module Boundaries**:
   - Resolve sender role solely by looking up the normalized E.164 sender phone via `identity.api.WhatsAppSenderLookupService` (`users` -> `ADMIN`/`TECHNICIAN`, else `customers` -> `CUSTOMER`). Free-text claims in messages are never trusted.
   - `whatsapp` owns only `webhook_events`, `conversations`, `whatsapp_outbox_messages`, message parsing, menu pagination, localisation bundles (`en`/`hi`/`mr`), and conversation flow orchestration. It delegates menu retrieval to `catalogue.api`, operating hours to `configpolicy.api`, and booking preview/creation/cancellation (including visiting-fee and cancellation snapshots via `pricing.api.CommercialPolicyResolver`) to `booking.api`.

4. **Transactional Outbox, 24-Hour Window & Dual Provider Adapters**:
   - Outbound messages are persisted to `whatsapp_outbox_messages` inside the same transaction as conversation/booking state transitions and dispatched asynchronously with exponential backoff retries, dead-letter tracking, and inbound delivery status updates (`SENT`, `DELIVERED`, `READ`, `FAILED`).
   - Free-form interactive/text replies are permitted only inside Meta's 24-hour customer service window (`conversations.last_inbound_at`); outside the window, approved `UTILITY` templates resolved via `WhatsAppTemplateResolver` are required.
   - `WhatsAppProvider` abstracts delivery behind two adapters: `MetaCloudWhatsAppProvider` (`provider-mode=meta`) and `FakeWhatsAppProvider` (`provider-mode=fake`, default in `local`/`test`), accompanied by a `local`-only admin-protected simulator endpoint.
   - `WhatsAppConfigurationValidator` fails fast on startup if `staging`/`production` (or `provider-mode=meta`) lacks required Meta environment variables or retains `CHANGE_ME_*` placeholders.

## Consequences

- **Positive**: Fast webhook acks, zero duplicate bookings under Meta retries, zero secret leaks in logs, clean ArchUnit module boundaries, full offline/CI testability via `FakeWhatsAppProvider`, and instant template renaming via environment variables.
- **Trade-offs**: Local development requires switching `WHATSAPP_PROVIDER_MODE=meta` (with valid Meta sandbox credentials and ngrok tunnel) when testing against Meta's live test number.
