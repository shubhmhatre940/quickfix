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
