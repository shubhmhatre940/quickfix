# Phase 4 Execution Plan — WhatsApp Customer Journey (Booking Capture)

**Branch**: `phase/4-whatsapp`  
**Authoritative Plan References**: Plan V2.0 Sections `3.1`, `5.3`, `7`, `12.4`, and `13`; Binding Decisions `FD-01`, `FD-02`, `FD-03`, `FD-04`, `FD-08`, `FD-09`, `FD-14`, `FD-15`, `FD-16` ([`docs/decision-register.md`](../decision-register.md)); Pre-Pilot Guardrails `GB-01`–`GB-04` ([`docs/go-live-blockers.md`](../go-live-blockers.md)).

---

## Scope Boundary

Build **WhatsApp customer booking capture and pre-assignment cancellation ONLY**. Technician matching, dispatch waves, offer acceptance, live customer tracking links, quotations, and direct payments begin in Phases 5–7.

---

## Deliverables & Implementation Steps

1. **Documentation & Architecture (`docs/`)**
   - Record ADR-0009 (`docs/adr/0009-whatsapp-webhook-outbox-and-conversation-engine.md`).
   - Document Meta Developer Console, test phone number, allowlist, HTTPS tunnel, signature verification, and local simulator setup in `docs/whatsapp-setup.md` (zero secrets).

2. **Database Schema (`database/migrations/V4__whatsapp_and_booking_capture.sql`)**
   - `customers` (owned by `identity`): UUID PK, unique `phone_e164`, display name, preferred language (`en`/`hi`/`mr`), opt-in status.
   - `customer_addresses` (owned by `booking`): UUID PK, customer FK, optional `service_area_id`, manual address/landmark/pincode, PostGIS `GEOGRAPHY(POINT, 4326)` with GiST index, `location_source` (`WHATSAPP_PIN` | `MANUAL_ADDRESS`).
   - `service_requests` (owned by `booking`): UUID PK, human-readable `booking_code`, category/service/issue refs, issue description, status (`CREATED` / `CANCELLED` in Phase 4, full §7.1 enum ready), optional off-hours `scheduled_for` slot (`FD-02`), customer consent timestamp, immutable integer-paise visiting fee / commission / cancellation policy snapshots from `CommercialPolicyResolver`, and cancellation audit fields (§7.4).
   - `service_request_media` (owned by `booking`): private object storage key, content type, size, SHA-256 checksum for optional customer photos and videos.
   - `webhook_events` (owned by `whatsapp`): unique `provider_event_id` persisted BEFORE processing, event timestamp, hashed sender phone, sanitised summary, processing status (`RECEIVED`, `PROCESSED`, `IGNORED_DUPLICATE`, `IGNORED_OUT_OF_ORDER`, `FAILED`).
   - `conversations` (owned by `whatsapp`): unique `phone_e164`, server-resolved `sender_role`, explicit state machine state, language, JSONB draft context, `last_inbound_at` (24-hour customer service window), `last_inbound_event_ts` (out-of-order guard), `expires_at` (session timeout), optimistic-locking `version`.
   - `whatsapp_outbox_messages` (owned by `whatsapp`): transactional outbox with message kind (`TEXT`, `REPLY_BUTTONS`, `LIST`, `TEMPLATE`), template key, JSONB payload, 24h window flag, retry attempts, exponential backoff `next_retry_at`, provider message ID, and delivery status tracking (`PENDING`, `SENT`, `DELIVERED`, `READ`, `FAILED`, `DEAD_LETTER`).

3. **Identity & Booking Capture (`com.quickfix.identity`, `com.quickfix.booking`, `com.quickfix.shared.storage`)**
   - Extend `identity.api` with `WhatsAppSenderLookupService` resolving registered phone numbers to `ADMIN`, `TECHNICIAN`, or `CUSTOMER` (auto-creating customer rows; never trusting free-text role claims).
   - Extend `LocalFilesystemObjectStorage` safely for customer booking media (`video/mp4`, `video/3gpp` with ISO BMFF `ftyp` magic-byte checks alongside image validation, while technician KYC stays strictly JPEG/PNG/WEBP/PDF).
   - Implement `booking` module (`BookingCaptureService` public API, domain state machine, repositories): booking preview via `CommercialPolicyResolver`, off-hours slot awareness via `OperationalPolicyLookupService` (`09:00–21:00 IST`), `CREATED` request creation with immutable policy snapshots and private media storage, and pre-assignment customer cancellation.

4. **WhatsApp Security, Webhook, Config Fail-Fast, Outbox & Dual Adapters (`com.quickfix.whatsapp`, `com.quickfix.shared.security`)**
   - Expose `GET` and `POST /api/webhooks/whatsapp` as public, CSRF-exempt routes in `SecurityConfig` while keeping all other unmapped routes deny-by-default.
   - Enforce `hub.verify_token` on `GET` and constant-time HMAC-SHA256 `X-Hub-Signature-256` with `WHATSAPP_APP_SECRET` on `POST`, plus sliding-window `WebhookRateLimiter` (`429 Retry-After`).
   - Persist every `provider_event_id` in `webhook_events` BEFORE async processing and acknowledge webhook requests rapidly (`< 2s` p95).
   - Fail fast on startup in non-local profiles (or `provider-mode=meta`) if any Meta environment variable is missing or placeholder (`CHANGE_ME_*`), while allowing local/test development with `FakeWhatsAppProvider` when empty. Never log credentials, raw phone numbers, or personal message bodies.
   - Implement `WhatsAppProvider` with `MetaCloudWhatsAppProvider` (`RestClient`) and `FakeWhatsAppProvider` + admin-authenticated `@Profile("local")` simulator endpoint.
   - Implement transactional outbox with 24-hour customer-service window enforcement (`WhatsAppTemplateResolver`), exponential backoff retries, dead-letter handling, and inbound status-webhook updates (`DELIVERED`/`READ`/`FAILED`).

5. **Dynamic Paginated Menu Builder, EN/HI/MR Bundles & Conversation State Machine**
   - Single `WhatsAppMenuLimitsProperties` config class holding Meta button/list/pagination/timeout/window limits.
   - Automatic reply buttons (≤ 3 options) vs interactive list (> 3 options) with automatic `Next`/`Previous` pagination when items exceed provider list limit (10 rows).
   - `whatsapp_en.properties`, `whatsapp_hi.properties`, `whatsapp_mr.properties` message bundles with `TEST MODE` / `PLACEHOLDER` labelling per `FD-15` & `GB-01`–`GB-04`.
   - Explicit conversation state machine supporting `Hi` -> language -> category -> sub-service -> issue -> description -> optional photo/video -> pin or manual address -> off-hours schedule choice (`FD-02`) -> visit fee + cancellation confirmation -> `CREATED` -> cancel before assignment, with restart/cancel keywords at every step, invalid-input recovery, and timeout reset.

6. **Verification & Release**
   - Unit tests: signature verification, config fail-fast, menu pagination (> 10 items), outbox 24h window & retries, every conversation transition/invalid input/timeout/cancel/restart/role spoofing.
   - PostGIS Testcontainers integration test (`Phase4WhatsAppBookingIT`): GET/POST webhook security, deny-by-default on other routes, rate limiting, duplicate/out-of-order idempotency, delivery status tracking, and full end-to-end journey with fake adapter from `Hi` to confirmed `CREATED` request and to `CANCELLED`.
   - Regenerate `docs/api-contracts/openapi.json` and frontend `src/api/generated.ts`; run all backend and frontend checks; update docs & `CHANGELOG.md`; push `phase/4-whatsapp`, merge `--no-ff` to `main`, and tag `phase-4-complete`.
