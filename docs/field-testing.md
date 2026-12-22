# QuickFix Phase 3 Manual Field-Testing Checklist (Technician Portal & GPS)

Use this checklist on **real low-cost Android phones** and commonly used mobile browsers (Chrome for Android, Samsung Internet, Safari on iOS where applicable) over **HTTPS** before starting pilot onboarding in Azad Nagar, Andheri West (`400053`).

> **Pre-Pilot Guardrail (`docs/go-live-blockers.md`)**: Until `GB-01`–`GB-04` are resolved, run field tests using **synthetic test technician accounts**, **synthetic placeholder document files**, and **TEST MODE** banners only. Never upload real Aadhaar/PAN/KYC documents.

---

## Test Environment Prerequisites

- [ ] Backend running over **HTTPS** (e.g., dev reverse proxy / HTTPS tunnel; Browser Geolocation requires a secure context on non-localhost devices).
- [ ] `frontend/technician-portal` reachable over HTTPS on test Android device (verify `CORS_TECHNICIAN_PORTAL_ORIGIN` and `COOKIE_SECURE=true` match HTTPS origin).
- [ ] Test technician account provisioned, `APPROVED`, `ACTIVE`, and has accepted the placeholder agreement version in **Profile & Skills**.
- [ ] Admin Dashboard open on a second browser/laptop signed in as `OPERATIONS_ADMIN` or `SUPER_ADMIN` to verify server-side status transitions and `audit_logs`.

---

## 1. Authentication, Session & Installable PWA

- [ ] Sign in on mobile Chrome with registered E.164 phone + password; confirm login succeeds and `localStorage` contains **no** auth tokens (inspect via Chrome Remote Debugging `chrome://inspect`).
- [ ] Verify language switcher switches all visible screens cleanly between **English (`en`)**, **Hindi (`hi`)**, and **Marathi (`mr`)**.
- [ ] Verify Chrome offers **"Install app" / "Add to Home Screen"** via `manifest.webmanifest`, and installed PWA launches cleanly in standalone mode.
- [ ] Verify unapproved (`PENDING`), `REJECTED`, or `SUSPENDED` technician **cannot** go online (server returns clear eligibility error listing blocking reasons).

---

## 2. Explicit Consent & GO ONLINE Flow

- [ ] Confirm browser location permission prompt does **not** appear automatically on page load or login.
- [ ] Open **Location Sharing** / **Dashboard** → verify clear explanation of why GPS is collected and browser background-tracking limitation (`PORTAL_ONLY`).
- [ ] Tap **GO ONLINE** → grant browser location permission → confirm:
  - [ ] First valid GPS fix is captured and accepted by `POST /api/technician/me/online`.
  - [ ] Persistent **`LOCATION SHARING ON`** indicator appears across screens.
  - [ ] Presence status shows **`AVAILABLE`** and location state shows **`LIVE`** (or **`DEGRADED`** if indoor accuracy > configured degraded threshold, e.g., `100m`).
  - [ ] Last update timestamp and accuracy (in meters) are displayed and refresh roughly every **30 seconds** in Waiting mode (or **10 seconds** when toggled to En-Route mode).
  - [ ] Session expiry countdown (~2 hours) is displayed and **Renew Session** extends expiry without dropping tracking.

---

## 3. Permission Denied, GPS Off, Timeout & Poor Accuracy

- [ ] **Permission Denied**: Deny location permission in browser settings → tap **GO ONLINE** → confirm clear recovery instructions appear, backend records `PERMISSION_DENIED`, and UI **never** displays `LIVE`.
- [ ] **GPS / Location Services Off**: Turn Android system Location OFF while online → confirm UI displays a clear GPS-unavailable warning and stops claiming `LIVE`.
- [ ] **Indoor / Poor Accuracy**: Move indoors / basement where GPS accuracy exceeds `100m` → confirm UI shows **`DEGRADED`** with actual accuracy in meters (and rejects/warns if > `500m`).
- [ ] **Stationary Throttling**: Stand completely still for 2 minutes → confirm client continues heartbeats while server throttles redundant tiny-movement snapshots (verify in DB `technician_location_snapshots` does not grow every second, while `technician_presence.last_seen_at` stays fresh).

---

## 4. Background Tab, Screen Lock, Tab Closed & Staleness (`45s`)

- [ ] **Tab Backgrounded**: Switch to another app (e.g., WhatsApp) for 60 seconds → check Admin Dashboard `/technicians`: confirm after **45 seconds** without updates, status transitions to **`LOCATION_STALE`** / **`STALE`** and displays last-updated timestamp (never `LIVE`).
- [ ] **Phone Locked**: Lock Android screen for 60 seconds → verify server marks **`LOCATION_STALE`** after threshold; unlock and return to portal tab → verify fresh update automatically recovers status to **`AVAILABLE` / `LIVE`**.
- [ ] **Tab Closed**: Swipe-close the mobile browser tab while online → verify no further updates arrive, status becomes **`LOCATION_STALE`** after `45s`, and eventually transitions to **`OFFLINE`** once the 2-hour session expires.

---

## 5. Network Loss & Automatic Retry

- [ ] Turn on **Airplane Mode** (or disable mobile data/Wi-Fi) while online → confirm:
  - [ ] UI immediately displays a network-offline / retry banner and **never** claims `LIVE` while updates fail to deliver.
  - [ ] Turn mobile data/Wi-Fi back ON within 30 seconds → confirm queued retry succeeds automatically and resumes fresh updates without requiring re-login.

---

## 6. GO OFFLINE & Rejection of Post-Offline Updates

- [ ] Tap **GO OFFLINE** → confirm:
  - [ ] Browser GPS icon disappears immediately (`navigator.geolocation.clearWatch` called).
  - [ ] Persistent `LOCATION SHARING ON` banner disappears immediately.
  - [ ] Status shows **`OFFLINE`** / **`STOPPED`**.
  - [ ] Confirm any stale/replayed `POST /api/technician/me/location` call is rejected with HTTP `409`.

---

## 7. Profile, Skills, Synthetic Document Upload & Admin Review

- [ ] Upload a valid synthetic JPEG/PNG/PDF (< 5 MB) in **Profile & Skills** → confirm upload succeeds and shows `PENDING` review badge.
- [ ] Attempt to upload a disallowed file type (e.g., `.txt` or `.exe` renamed to `.jpg`) or oversized file (> 5 MB) → confirm backend rejects with clear `400` validation error.
- [ ] In Admin Dashboard `/technicians`, download/view the uploaded document as `OPERATIONS_ADMIN` → confirm file downloads cleanly AND an `ADMIN_DOCUMENT_ACCESSED` entry appears in `audit_logs`.
- [ ] Suspend the online technician from Admin Dashboard → confirm their presence immediately becomes **`SUSPENDED` / `STOPPED`** and subsequent location updates are rejected.

---

## 8. Phase 5 — End-to-End Dispatch, Live Operations Map & Customer Tracking

> **Pending Manual Real-Device Verification**: Real-phone HTTPS browser GPS testing on Android/iOS has not yet been performed (no live production HTTPS domain or physical multi-device pilot run yet). Complete Sections 1–8 on real phones over HTTPS prior to pilot launch.

### 8.1 Progressive Dispatch & Offer Countdown (Technician Portal)
- [ ] Confirm a booking inside configured operating hours (`09:00–21:00 IST`) starts Wave 1 (`0–1 km`) within **5 seconds**; outside operating hours, booking stays `CREATED` and never dispatches early.
- [ ] Confirm the Technician Portal `/offers` screen displays the incoming offer with a **live 15-second countdown**, service name, issue description, **locality only** (no full street address or customer phone), and placeholder visit fee.
- [ ] Confirm **Decline** immediately closes the offer and advances dispatch without re-notifying the declining technician.
- [ ] Confirm **Accept** atomically assigns the technician (`BUSY`), closes competing offers (`LOST`), unlocks the full customer address + phone + **Navigate with Google Maps** link, and switches the technician's location cadence to **`EN_ROUTE` (`10s`)**.
- [ ] Tap **Start Travel (`EN_ROUTE`)** and then **Mark Arrived (`ARRIVED`)** on mobile → confirm status updates propagate to Admin Live Operations Map and Customer Tracking page in real time.
- [ ] Cancel an assigned job with a mandatory reason → confirm booking transitions to **`REASSIGNING`**, previous tracking link returns **revoked (`410`)**, technician is never re-offered that booking, and **3 cancellations in 7 days** flags `reliability_review_required = true` for admin review.

### 8.2 Admin Live Operations Map & Alert Queue (`frontend/admin-dashboard` `/live-map`)
- [ ] Open `/live-map` as `OPERATIONS_ADMIN` or `SUPER_ADMIN` → confirm Leaflet map loads with configured tile attribution (`© OpenStreetMap contributors` in dev; configured provider in prod), online technicians appear with honest **`LIVE`**, **`DEGRADED`**, and **`STALE (NOT LIVE)`** badges + timestamps, and `ADMIN_LIVE_MAP_VIEWED` is written to `audit_logs`.
- [ ] Confirm `FINANCE_ADMIN` / `SUPPORT_AGENT` cannot call `/api/admin/live-map` or `/api/admin/requests/{id}/assign` (`403` + `SECURITY_ACCESS_DENIED` audit log).
- [ ] Let all waves expire without acceptance → confirm booking moves to **`NO_TECHNICIAN`**, appears in the **NO_TECHNICIAN Alert Queue**, does **not** loop infinitely, supports customer `"retry"` via WhatsApp, and supports audited **Manual Assignment** (mandatory reason required).
- [ ] Temporarily disconnect laptop Wi-Fi for 10 seconds → confirm STOMP indicator switches to **Reconnecting** and automatically recovers on reconnect.

### 8.3 Customer Live Tracking Page (`frontend/customer-tracking` `/track/:token`)
- [ ] Open the booking-scoped signed tracking URL from the customer outbox on a mobile browser (incognito / no login) → confirm:
  - [ ] Only the assigned technician's **first name**, service, and marker are shown (no other technicians, no technician phone number).
  - [ ] While GPS is fresh (`<= 45s`) and `LIVE`, displays **"Your technician is on the way. Live location."** and a conservative ETA range (never an exact arrival time).
  - [ ] Pause technician GPS updates for `> 45s` → confirm badge switches to **`STALE (NOT LIVE)`**, wording updates to **"Location not live. Last updated {n} minutes ago."**, and ETA range disappears immediately.
  - [ ] Switch language to **Hindi (`hi`)** and **Marathi (`mr`)** → confirm localized wording renders with `NEEDS_REVIEW` banner until native-speaker sign-off.
  - [ ] Cancel the booking → confirm tracking page immediately switches to **Tracking closed** and reloading the link returns HTTP `410`.
  - [ ] Attempt to subscribe to another booking's STOMP topic using this token → confirm server rejects and writes `SECURITY_WEBSOCKET_ACCESS_DENIED` to `audit_logs`.
