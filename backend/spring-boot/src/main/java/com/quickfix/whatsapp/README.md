# `whatsapp` Module

## Responsibility

Integrates with the Meta WhatsApp Business Platform / Cloud API: exposes `GET`/`POST /api/webhooks/whatsapp` protected by `WHATSAPP_WEBHOOK_VERIFY_TOKEN`, constant-time HMAC-SHA256 `X-Hub-Signature-256` (`WHATSAPP_APP_SECRET`), and `WebhookRateLimiter`; persists provider event IDs in `webhook_events` before async processing; resolves sender roles strictly from registered phone numbers via `identity.api`; drives the explicit EN/HI/MR customer booking conversation state machine with dynamic paginated menus; enforces Meta's 24-hour window via a transactional outbox; resolves provider template names from configuration (`WhatsAppTemplateResolver`); and abstracts Meta delivery behind `WhatsAppProvider` (`MetaCloudWhatsAppProvider` and `FakeWhatsAppProvider` + local-only simulator).

## Owned Data

- `webhook_events`
- `conversations`
- `whatsapp_outbox_messages`

## Exported Interfaces (`com.quickfix.whatsapp.api`)

- `WhatsAppTemplateKey` — logical keys for all transactional `UTILITY` templates documented in `docs/whatsapp-templates.md`.
- `WhatsAppTemplateResolver` — resolves configured Meta template names from `quickfix.whatsapp.templates.*` (`WHATSAPP_TPL_*` environment variables) and supported language codes (`en`, `hi`, `mr`).

## Boundaries

- Calls `identity.api.WhatsAppSenderLookupService`, `catalogue.api.BotCatalogueService`, and `booking.api.BookingCaptureService` strictly through public module APIs; never calculates fees or commission and never imports another module's repositories.
- Keeps Meta button/list/pagination/timeout/window limits in `WhatsAppMenuLimitsProperties`.
- Never logs full phone numbers, personal message bodies, or Meta credentials.

## Implementation Status

- Phase 4 implemented: booking capture, pre-assignment cancellation, outbox, dual adapters, and local simulator.
- Phases 5–8 will add dispatch offer alerts, live tracking link templates, quotation approvals, direct-payment dual confirmation, weekly statements, and warranty prompts.
