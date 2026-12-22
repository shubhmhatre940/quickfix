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

### Step 4: Start the Backend With `.env` Loaded & Expose Over HTTPS Tunnel

> **Important**: Spring Boot does **not** automatically load `backend/spring-boot/.env`. You must load `.env` into the **same terminal window** that runs `.\mvnw.cmd spring-boot:run`, and restart the backend whenever you edit `WHATSAPP_WEBHOOK_VERIFY_TOKEN` (or any other `.env` value).

#### Terminal 1 — Stop Any Stale Backend on Port 8080 and Start Fresh (Windows PowerShell)

Run from the repository root (`quickfix`). This stops only whatever process is listening on port `8080` (leaving IDE Java language servers untouched), loads `backend\spring-boot\.env` cleanly without printing any secrets, and starts the backend in the same window:

```powershell
# 1. Stop any stale process currently listening on port 8080 (does NOT touch IDE Java servers)
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
  Select-Object -ExpandProperty OwningProcess -Unique |
  ForEach-Object { Stop-Process -Id $_ -Force }

# 2. Point JAVA_HOME to JDK 21
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

# 3. Load backend\spring-boot\.env into this PowerShell session (strips \r and outer quotes; prints nothing)
Get-Content -LiteralPath "backend\spring-boot\.env" | ForEach-Object {
  $line = $_.Trim()
  if ($line -and -not $line.StartsWith('#') -and $line.Contains('=')) {
    $k, $v = $line -split '=', 2
    $k = $k.Trim()
    $v = $v.Trim()
    if ($v.Length -ge 2 -and (($v.StartsWith('"') -and $v.EndsWith('"')) -or ($v.StartsWith("'") -and $v.EndsWith("'")))) {
      $v = $v.Substring(1, $v.Length - 2).Trim()
    }
    [Environment]::SetEnvironmentVariable($k, $v, 'Process')
  }
}

# 4. Start the backend in this same window (must stay open while testing)
Set-Location backend\spring-boot
.\mvnw.cmd spring-boot:run
```

Wait until logs show `WhatsApp Cloud API configuration validated (providerMode=meta)` and `Started QuickFixApplication`.

#### Optional Local Pre-Check Before Clicking "Verify and save" in Meta (No Secrets Printed)

In a second PowerShell window where `.env` is loaded (step 3 above), confirm the running backend echoes `12345` with HTTP `200`:

```powershell
$res = & curl.exe -sS -G "http://localhost:8080/api/webhooks/whatsapp" `
  --data-urlencode "hub.mode=subscribe" `
  --data-urlencode "hub.verify_token=$($env:WHATSAPP_WEBHOOK_VERIFY_TOKEN)" `
  --data-urlencode "hub.challenge=12345" `
  -w "`nHTTP:%{http_code}"
$res
```

Expected output:
```text
12345
HTTP:200
```

#### Terminal 2 — Start the HTTPS Tunnel (`ngrok`)

If an old ngrok tunnel is running, close it first (`Get-Process ngrok -ErrorAction SilentlyContinue | Stop-Process -Force`), then start a single tunnel to port `8080`:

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
   - **Verify token**: exact value you set in `WHATSAPP_WEBHOOK_VERIFY_TOKEN` (no extra spaces before or after)
3. Click **Verify and save**. Meta sends:
   ```text
   GET /api/webhooks/whatsapp?hub.mode=subscribe&hub.verify_token=<token>&hub.challenge=<challenge>
   ```
   QuickFix validates the token in constant time and echoes `<challenge>` (`200 text/plain`).
4. Under **Webhook fields**, click **Manage** and subscribe to **`messages`**.

### Troubleshooting `403 INVALID_WEBHOOK_VERIFY_TOKEN`
- **Opening the callback URL directly in a browser**: Visiting `https://<your-static-ngrok-domain>/api/webhooks/whatsapp` in Chrome/Edge sends **no** `hub.mode` or `hub.verify_token` query parameters, so `HTTP 403 INVALID_WEBHOOK_VERIFY_TOKEN` is **expected**. Use Meta's **Verify and save** button or the `curl.exe` command above instead.
- **Check ngrok request inspector (`http://127.0.0.1:4040`)**: Look for requests whose `User-Agent` is `facebookplatform/1.0` (Meta) vs `Mozilla/5.0` (your browser). If Meta's `GET` returned `200 OK`, verification already succeeded.
- **Edited `.env` without restarting the backend**: Any change to `WHATSAPP_WEBHOOK_VERIFY_TOKEN` in `backend/spring-boot/.env` only takes effect after stopping the old backend on port `8080`, reloading `.env`, and restarting `.\mvnw.cmd spring-boot:run`.
- **Started backend without loading `.env`**: In the `local` profile, omitting `.env` falls back to `WHATSAPP_PROVIDER_MODE=fake` with an empty `WHATSAPP_WEBHOOK_VERIFY_TOKEN`, rejecting verification with `"Webhook verify token is not configured in the running backend environment"`.
- **Formatting in `backend/spring-boot/.env`**: Keep one line `WHATSAPP_WEBHOOK_VERIFY_TOKEN=<value>` with no duplicate key lines and no spaces around `=`. The backend trims accidental `\r`, leading/trailing whitespace, and matching outer quotes when loading `.env`, while still requiring an exact byte-for-byte match on Meta's incoming `hub.verify_token` query parameter.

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
