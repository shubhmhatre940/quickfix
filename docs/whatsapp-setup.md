# QuickFix Meta WhatsApp Cloud API Setup Guide

This guide explains how to connect QuickFix to the **Meta WhatsApp Business Platform (Cloud API)** for sandbox development and testing — **without committing any secrets** — and how to test locally using the built-in fake adapter and simulator.

> **Pre-Pilot Guardrail (`FD-15`, `FD-16`, `GB-04`)**
> - Use ONLY the **Meta Cloud API test phone number** and **allowlisted test recipient phone numbers** during development.
> - Do **not** use real customer personal data, real addresses, or real payments until all blockers in [`docs/go-live-blockers.md`](go-live-blockers.md) are resolved.
> - **Never** commit real tokens, app secrets, or `.env` files to Git.

---

## Option A: Local Development Without Meta (Fake Adapter + Simulator)

By default in the `local` and `test` Spring profiles, `WHATSAPP_PROVIDER_MODE=fake` is active. You do **not** need Meta credentials to test the full booking capture flow locally.

1. Keep `WHATSAPP_PROVIDER_MODE=fake` in `backend/spring-boot/.env` (Meta token variables may remain empty or placeholder values in `local` profile when using `fake`).
2. Start PostgreSQL + PostGIS and the Spring Boot backend (`SPRING_PROFILES_ACTIVE=local`).
3. Sign in to the Admin Dashboard (`SUPER_ADMIN` or `OPERATIONS_ADMIN`) or use authenticated Swagger UI (`http://localhost:8080/swagger-ui.html`) to call the local-only simulator endpoints:
   - `POST /api/admin/whatsapp/simulator/inbound` — injects a simulated customer WhatsApp message (text, reply button tap, list selection, location pin, or synthetic photo/video) through the real conversation engine, booking service, and outbox.
   - `GET /api/admin/whatsapp/simulator/outbound` — lists all outbound messages captured by `FakeWhatsAppProvider` (with rendered text, buttons, lists, and templates).
   - `DELETE /api/admin/whatsapp/simulator/outbound` — clears the in-memory fake outbox capture between manual test runs.

*(The simulator controller is annotated `@Profile("local")` and is completely absent in `staging` and `production`.)*

---

## Option B: Connect Meta Cloud API Sandbox via HTTPS Tunnel

### Step 1: Create a Meta App & Enable WhatsApp
1. Sign in to **Meta for Developers** (`developers.facebook.com`) and create a **Business** app.
2. Add the **WhatsApp** product to the app.
3. Open **WhatsApp -> API Setup**:
   - Note the **Phone Number ID** (`WHATSAPP_PHONE_NUMBER_ID`).
   - Note the **WhatsApp Business Account ID** (`WHATSAPP_BUSINESS_ACCOUNT_ID`).
   - Under **To**, add your own test phone number(s) to the allowlisted recipient list and verify via OTP.
   - Generate a **System User Access Token** (recommended over temporary 24-hour tokens) in **Meta Business Settings -> Users -> System Users** with `whatsapp_business_messaging` and `whatsapp_business_management` permissions (`WHATSAPP_ACCESS_TOKEN`).
4. Open **App Settings -> Basic**:
   - Reveal and copy the **App Secret** (`WHATSAPP_APP_SECRET`). QuickFix uses this to verify `X-Hub-Signature-256` on every inbound `POST` webhook.

### Step 2: Generate a Webhook Verify Token
1. Generate a random 32+ character alphanumeric string (e.g., from a password manager).
2. Store it in `backend/spring-boot/.env` as `WHATSAPP_WEBHOOK_VERIFY_TOKEN` (keep this file untracked).

### Step 3: Configure `backend/spring-boot/.env`
Set the following variables in your local `backend/spring-boot/.env` (never commit real values):

```env
WHATSAPP_PROVIDER_MODE=meta
WHATSAPP_API_BASE_URL=https://graph.facebook.com/v21.0
WHATSAPP_PHONE_NUMBER_ID=<your-meta-phone-number-id>
WHATSAPP_BUSINESS_ACCOUNT_ID=<your-waba-id>
WHATSAPP_ACCESS_TOKEN=<your-system-user-access-token>
WHATSAPP_APP_SECRET=<your-meta-app-secret>
WHATSAPP_WEBHOOK_VERIFY_TOKEN=<your-generated-verify-token>
```

Optional template name overrides (defaults match [`docs/whatsapp-templates.md`](whatsapp-templates.md)):
```env
WHATSAPP_DEFAULT_LANGUAGE=en
WHATSAPP_TPL_BOOKING_CONFIRMED=booking_confirmed
```

> **Fail-Fast Guarantee**: In `staging` and `production` (or whenever `WHATSAPP_PROVIDER_MODE=meta`), backend startup fails immediately if any of the six required Meta variables is blank or still starts with `CHANGE_ME_`. Values are never logged.

### Step 4: Expose Local Backend Over HTTPS Tunnel
Start your local backend on port `8080`, then start an HTTPS tunnel (for example `ngrok`):

```powershell
ngrok http --url=<your-static-ngrok-domain> 8080
```

Verify tunnel health:
```text
GET https://<your-static-ngrok-domain>/actuator/health -> {"status":"UP"}
```

### Step 5: Register & Verify the Webhook in Meta Developer Console
1. In Meta Developer Console, open **WhatsApp -> Configuration -> Webhook -> Edit**.
2. Enter:
   - **Callback URL**: `https://<your-static-ngrok-domain>/api/webhooks/whatsapp`
   - **Verify token**: exact value you set in `WHATSAPP_WEBHOOK_VERIFY_TOKEN`
3. Click **Verify and save**. Meta sends:
   ```text
   GET /api/webhooks/whatsapp?hub.mode=subscribe&hub.verify_token=<token>&hub.challenge=<challenge>
   ```
   QuickFix validates the token in constant time and echoes `<challenge>` (`200 text/plain`).
4. Under **Webhook fields**, click **Manage** and subscribe to **`messages`**.

### Step 6: End-to-End Smoke Test (Sandbox)
1. From an allowlisted WhatsApp phone, send `Hi` to Meta's test WhatsApp number.
2. Verify in ngrok inspector (`http://127.0.0.1:4040`) that Meta's `POST /api/webhooks/whatsapp` returns `200 OK` in under 2 seconds.
3. Walk through: language selection (`EN`/`HI`/`MR`) -> dynamic active category -> sub-service -> issue -> description -> skip or send a synthetic test image -> share a location pin (inside Azad Nagar `400053`) or manual address -> review visiting fee + cancellation summary -> tap **Confirm booking**.
4. Confirm a `service_requests` row with status `CREATED` is saved in PostgreSQL, then tap **Cancel booking** to verify pre-assignment cancellation transitions it to `CANCELLED`.
5. Stop the ngrok tunnel (`Ctrl+C`) when finished testing.

---

## Security Checklist Before Production Go-Live

- [ ] Replace dev tunnel URL with production HTTPS domain (`GB-02`).
- [ ] Complete Meta Business verification and register production WhatsApp phone number (`GB-04`).
- [ ] Submit and approve all 11 `UTILITY` templates in [`docs/whatsapp-templates.md`](whatsapp-templates.md) in English, Hindi, and Marathi; override any renamed templates via `WHATSAPP_TPL_*` env vars.
- [ ] Store all Meta credentials in the production secret manager (never `.env` files in Git).
- [ ] Confirm `WHATSAPP_PROVIDER_MODE=meta` and `SPRING_PROFILES_ACTIVE=production` so fail-fast validation enforces real credentials and the local simulator controller is disabled.
