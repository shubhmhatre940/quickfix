# QuickFix Go-Live Blockers (Pre-Pilot Unavailable Items)

This register tracks external business, legal, financial, and platform items marked **`NOT YET AVAILABLE`** in [`docs/decision-register.md`](decision-register.md) (`FD-15`).

> **MANDATORY PRE-PILOT SAFETY RULE**
> Until **all four blockers below** are resolved and formally signed off:
> 1. **Use placeholders and test mode only.**
> 2. **Do NOT accept or transfer real money.**
> 3. **Do NOT collect or store real customer personal data** (real phone numbers, real home addresses) **or real technician KYC documents**.
> 4. **Every UI screen, statement, and WhatsApp message that depends on any item below MUST display a clear `TEST MODE` or `PLACEHOLDER` label.**

---

## Blocker Register

| ID | Unavailable Item | Status | What Is Needed Before Real Customers & Real Money | Dependent Screens, Messages & Config |
| --- | --- | --- | --- | --- |
| **GB-01** | **Company Bank Account & Official Business UPI ID** | `NOT YET AVAILABLE` | 1. Open an official QuickFix business bank account and official business UPI ID (never route weekly commission remittances to a founder's personal account per Plan V2.0 §8.4).<br>2. Establish the Finance Admin weekly bank/UPI statement verification workflow for matching technician UTRs.<br>3. Replace placeholder bank/UPI details in admin configuration and verify one controlled end-to-end test remittance before pilot launch. | - Technician Portal: weekly dues & remittance payment instructions screen (`PLACEHOLDER` / `TEST MODE`)<br>- Weekly commission statements (`PLACEHOLDER` bank/UPI header)<br>- Admin Dashboard: remittance verification & reconciliation queue (`TEST MODE`)<br>- WhatsApp weekly due & overdue reminder messages (`TEST MODE`) |
| **GB-02** | **Production Domain Name & HTTPS/TLS Hosting** | `NOT YET AVAILABLE` | 1. Register the official QuickFix production domain and configure clean origin isolation for backend API, Technician Portal, Admin Dashboard, and Customer Tracking Page.<br>2. Provision valid production HTTPS/TLS certificates (mandatory for Browser Geolocation `watchPosition()`, Secure `HttpOnly` cookies, `wss://` WebSockets, and Meta production webhooks).<br>3. Replace local/tunnel URLs and update backend CORS origins, tracking base URL, and reverse-proxy configuration. | - Customer WhatsApp tracking links (`/track/{signedToken}` showing `TEST MODE` banner until production domain is live)<br>- Technician Portal & Admin Dashboard login/header banners (`TEST MODE`)<br>- Meta webhook callback URL (currently exposed via dev tunnel only) |
| **GB-03** | **Legal Agreements (CA & Lawyer Review)** | `NOT YET AVAILABLE` | 1. Obtain lawyer review and sign-off on: (a) versioned Technician Platform & Weekly Commission Agreement (including location-sharing consent, direct-payment reporting, overdue pause terms), (b) Customer Terms of Service, Cancellation Policy, and Workmanship Warranty Terms, (c) Indian data-protection/privacy notice and KYC/location retention policy.<br>2. Obtain Chartered Accountant (CA) sign-off on: GST applicability, commission-receivable invoicing/accounting treatment for direct cash/UPI jobs, and confirmation that the workflow is not an escrow or wallet.<br>3. Finalise the repository `LICENSE` (currently a placeholder). | - Technician onboarding agreement acceptance screen (`PLACEHOLDER — NOT LEGAL ADVICE`)<br>- KYC upload flow (synthetic fixtures only — no real KYC documents)<br>- Customer booking confirmation, cancellation summary, and warranty summary messages (`PLACEHOLDER` / `TEST MODE`)<br>- Weekly commission statement / receipt-like summary footers (`PLACEHOLDER`) |
| **GB-04** | **Meta Business Verification & Production WhatsApp Business Account** | `NOT YET AVAILABLE` | 1. Complete Meta Business Portfolio verification for the QuickFix legal entity.<br>2. Register and verify the official production WhatsApp Business phone number (replacing the Meta Cloud API sandbox test phone number and allowlisted recipient list).<br>3. Submit and obtain Meta approval for all outbound WhatsApp message templates in **English, Hindi, and Marathi** (required outside the 24-hour customer service window).<br>4. Generate production System User tokens stored exclusively in the production secret manager / environment variables and remove dev webhook tunnels. | - All WhatsApp customer chatbot flows (`TEST MODE` indicator during sandbox dev)<br>- Technician WhatsApp job offers, reminders, and payment prompts (`TEST MODE`)<br>- Admin Dashboard WhatsApp webhook/outbox status views (`TEST MODE`) |
| **GB-05** | **Live WhatsApp Delivery Verified With a Real Number** | `NOT YET AVAILABLE` | 1. Resolve the locked Meta test account and obtain Meta approval for the official QuickFix WhatsApp display name.<br>2. Verify end-to-end live WhatsApp delivery (booking confirmation, technician offer alerts, tracking links, no-technician retry, status updates) with a real WhatsApp phone number on Meta Cloud API.<br>3. Until resolved, all development and automated testing runs strictly through the `WhatsAppProvider` interface with `FakeWhatsAppProvider` and the local-only admin outbox viewer. | - Customer WhatsApp booking, dispatch searching, assigned tracking link, status updates, and `NO_TECHNICIAN` retry notifications<br>- Technician WhatsApp offer alerts and interactive accept/decline |
| **GB-06** | **Production-Grade Map Tile Provider (Domain-Restricted Key)** | `NOT YET AVAILABLE` | 1. Provision a production-grade map tile provider (e.g., Mapbox, MapTiler, Google Maps Tiles, or commercial OSM host) compliant with production usage terms.<br>2. Configure a domain-restricted API key via `VITE_MAP_TILE_URL`, `VITE_MAP_TILE_API_KEY`, and `VITE_MAP_ATTRIBUTION` environment variables.<br>3. Replace the local-dev default public OpenStreetMap tile URL (`https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png`), which is strictly for local development only, while preserving required map attribution on every map. | - Admin Dashboard: Live Operations Map (`frontend/admin-dashboard`)<br>- Customer Tracking Page: Assigned technician map (`frontend/customer-tracking`) |

---

## Development-Time Rules Until Blockers Close

1. **WhatsApp sandbox**: Use the Meta Cloud API test phone number and allowlisted test recipient list only, with webhooks forwarded via a secure HTTPS development tunnel (`FD-16`). All tokens (`WHATSAPP_ACCESS_TOKEN`, `WHATSAPP_APP_SECRET`, `WHATSAPP_WEBHOOK_VERIFY_TOKEN`, `WHATSAPP_PHONE_NUMBER_ID`) must come from environment variables only.
2. **Visiting fees & bank/UPI values**: Seed clearly labelled placeholder amounts and placeholder bank/UPI strings in admin configuration so flows can be tested end-to-end without touching real money.
3. **Synthetic data only**: Use reserved/synthetic phone numbers, dummy addresses within Azad Nagar (`400053`), and synthetic non-sensitive placeholder files for upload testing — never real customer PII or real KYC documents.
4. **Visible labels**: Every screen, receipt-like summary, weekly statement, agreement text, and outbound test message tied to `GB-01`–`GB-04` must visibly show **`TEST MODE`** or **`PLACEHOLDER`** until the corresponding blocker is formally marked `RESOLVED` in this file.

---

## Go-Live Sign-Off Gate (Required Before Pilot Launch — Phase 9)

- [ ] **GB-01 Resolved**: Official QuickFix business bank account & UPI ID live, configured in Admin Dashboard, and reconciled in a controlled test cycle.
- [ ] **GB-02 Resolved**: Production domain live with valid HTTPS/TLS, separate app origins, private PostgreSQL/PostGIS, and production webhook URL.
- [ ] **GB-03 Resolved**: Written CA & lawyer sign-off archived; final versioned agreements loaded into Admin Dashboard; privacy/KYC controls audited.
- [ ] **GB-04 Resolved**: Meta Business verification complete; production WhatsApp number active; English, Hindi, and Marathi templates approved; production secrets stored in secret manager.
- [ ] **GB-05 Resolved**: Live WhatsApp delivery verified end-to-end with a real phone number (account unlocked, display name approved, real outbound/inbound tested across EN/HI/MR).
- [ ] **GB-06 Resolved**: Production-grade map tile provider configured with domain-restricted API key and compliant attribution on all maps (replacing public OSM dev tiles).
- [ ] **Test-Mode Removal Verified**: All `TEST MODE` / `PLACEHOLDER` banners disabled only after all six blockers above are checked off and signed by the founder.
