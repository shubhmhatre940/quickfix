# QuickFix Customer Tracking Page

Lightweight, mobile-first React + TypeScript (strict mode) web page opened by customers via a short-lived signed tracking link (`/track/{signedToken}`) sent in WhatsApp after technician assignment.

## Security & Privacy Rules

- Booking-scoped only: reveals exclusively the technician assigned to that booking and current job status — never exposes other online technicians.
- Token expires automatically and is immediately closed upon job completion or cancellation.
- Displays `LIVE` only when updates are within the freshness threshold; otherwise clearly displays `LAST UPDATED` / `LOCATION STALE` with timestamp and accuracy.
- Customer requires no app installation or account login.

## Status

Repository skeleton only. Application scaffolding will be added in **Phase 1** and tracking functionality in **Phase 5**.
