# QuickFix WhatsApp Message Templates Catalogue

This document defines the Meta WhatsApp Business Cloud API message templates required by QuickFix for transactional notifications sent outside or across the 24-hour customer service window.

> **Governance & Pre-Pilot Guardrails**
> - **Binding decisions**: Languages (`en`, `hi`, `mr`), operating hours (`09:00–21:00 IST`), portal-only tracking, direct Cash/UPI payment confirmation (UTR-only proof), and admin-reviewed weekly commission cycle come from [`docs/decision-register.md`](decision-register.md) (`FD-01`–`FD-16`).
> - **Go-live blockers (`GB-01`–`GB-04`)**: Until Meta Business verification (`GB-04`), production domain (`GB-02`), company bank/UPI (`GB-01`), and legal review (`GB-03`) are complete (see [`docs/go-live-blockers.md`](go-live-blockers.md)), submit templates only on your verified Meta Business Portfolio when ready, and keep weekly remittance / test-mode environments using synthetic data only.
> - **Translation status**: All Hindi (`hi`) and Marathi (`mr`) template bodies below are marked **`NEEDS_REVIEW`** until reviewed by a native speaker prior to Meta submission.
> - **Zero hardcoded template names**: Backend code reads every template name from Spring configuration (`quickfix.whatsapp.templates.*` / `WHATSAPP_TPL_*` environment variables) via `WhatsAppTemplateResolver`, so any template can be renamed after Meta review without a code change.

---

## Meta `UTILITY` Compliance & Privacy Rules

1. **Category**: Every template below uses **`UTILITY`**. None contain promotional wording, discounts, upsells, referral asks, or marketing calls to action, preventing Meta rejection or reclassification to `MARKETING`.
2. **Arrival Check-In Code Category Note**: `arrival_otp_verification` is categorised as **`UTILITY`** (not `AUTHENTICATION`) because it is an in-person booking arrival check-in code tied to an active job, not an account-login OTP (Meta `AUTHENTICATION` templates enforce fixed login copy and prohibit booking/technician context).
3. **No Sensitive Data**:
   - **Never** include full customer street/flat addresses, customer phone numbers, personal UPI IDs, bank account numbers, or KYC numbers inside templates. Use only short booking/statement references, locality/area names (e.g., `Azad Nagar`), and first names.
   - **Never** include monetary amounts unless required for the specific user action (quote approval, direct payment confirmation, weekly commission statement/reminder).
   - **Never** describe direct customer-to-technician payments as "gateway-verified", "escrow", or "wallet".
4. **Meta Formatting Rules Checked**:
   - Template names use lowercase ASCII letters, digits, and underscores (`^[a-z][a-z0-9_]{1,511}$`).
   - Placeholders are sequential (`{{1}}`, `{{2}}`, ...) with identical meaning across `en`, `hi`, and `mr`.
   - No body starts or ends with a bare variable `{{n}}`.
   - Dynamic URL buttons use a single suffix variable `{{1}}` appended to the configured production domain.
   - Button text stays within Meta's 25-character button label limit.

---

## Quick Reference Index & Configuration Keys

| # | Logical Key (`WhatsAppTemplateKey`) | Default Template Name | Environment Variable Override | Category | Recipient | Triggering System Event | Buttons |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `BOOKING_CONFIRMED` | `booking_confirmed` | `WHATSAPP_TPL_BOOKING_CONFIRMED` | `UTILITY` | Customer | `BookingConfirmedEvent` | Quick Reply (`Cancel booking`) |
| 2 | `BOOKING_SCHEDULED_REMINDER` | `booking_scheduled_reminder` | `WHATSAPP_TPL_BOOKING_SCHEDULED_REMINDER` | `UTILITY` | Customer | `BookingReminderDueEvent` | Quick Replies (`Confirm booking`, `Cancel booking`) |
| 3 | `TECHNICIAN_OFFER_ALERT` | `technician_offer_alert` | `WHATSAPP_TPL_TECHNICIAN_OFFER_ALERT` | `UTILITY` | Technician | `DispatchOfferCreatedEvent` | Dynamic URL (`Open portal`) |
| 4 | `TECHNICIAN_ASSIGNED_TRACKING` | `technician_assigned_tracking` | `WHATSAPP_TPL_TECHNICIAN_ASSIGNED_TRACKING` | `UTILITY` | Customer | `TechnicianAssignedEvent` | Dynamic URL (`Track arrival`) |
| 5 | `ARRIVAL_OTP_VERIFICATION` | `arrival_otp_verification` | `WHATSAPP_TPL_ARRIVAL_OTP_VERIFICATION` | `UTILITY` | Customer | `TechnicianArrivedEvent` | None |
| 6 | `QUOTE_APPROVAL_REQUEST` | `quote_approval_request` | `WHATSAPP_TPL_QUOTE_APPROVAL_REQUEST` | `UTILITY` | Customer | `QuoteSubmittedEvent` | Quick Replies (`Approve quote`, `Request revision`) |
| 7 | `JOB_COMPLETION_CONFIRMATION` | `job_completion_confirmation` | `WHATSAPP_TPL_JOB_COMPLETION_CONFIRMATION` | `UTILITY` | Customer | `JobMarkedCompletedEvent` | Quick Replies (`Confirm completed`, `Report issue`) |
| 8 | `PAYMENT_CONFIRMATION_REQUEST` | `payment_confirmation_request` | `WHATSAPP_TPL_PAYMENT_CONFIRMATION_REQUEST` | `UTILITY` | Customer | `DirectPaymentReportedEvent` | Quick Replies (`Confirm payment`, `Report mismatch`) |
| 9 | `BOOKING_FOLLOWUP_REMINDER` | `booking_followup_reminder` | `WHATSAPP_TPL_BOOKING_FOLLOWUP_REMINDER` | `UTILITY` | Customer | `PendingActionReminderEvent` | Quick Reply (`View booking`) |
| 10 | `WEEKLY_COMMISSION_STATEMENT` | `weekly_commission_statement` | `WHATSAPP_TPL_WEEKLY_COMMISSION_STATEMENT` | `UTILITY` | Technician | `WeeklyStatementGeneratedEvent` | Dynamic URL (`View statement`) |
| 11 | `WEEKLY_COMMISSION_REMINDER` | `weekly_commission_reminder` | `WHATSAPP_TPL_WEEKLY_COMMISSION_REMINDER` | `UTILITY` | Technician | `WeeklyRemittanceReminderDueEvent` | Dynamic URL (`Submit UTR`) |

---

## 1. Booking Confirmation

- **Template Name**: `booking_confirmed`
- **Config Override**: `WHATSAPP_TPL_BOOKING_CONFIRMED` (`quickfix.whatsapp.templates.booking-confirmed`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `BookingConfirmedEvent` — emitted immediately after a customer confirms a service request (and acknowledges the visiting fee in-session).
- **Privacy Guardrail**: Contains locality/area only (never full street/flat address) and omits redundant fee breakdowns already shown prior to confirmation.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Localised sub-service name | `Fan repair and installation` |
| `{{3}}` | Locality / service area name (not full address) | `Azad Nagar, Andheri West` |
| `{{4}}` | Requested dispatch or scheduled window (IST) | `Today, 10:00 AM - 11:00 AM IST` |

### Language Versions

- **English (`en`)**
  > QuickFix booking {{1}} is confirmed for {{2}} in {{3}}. Service window: {{4}}. We will notify you as soon as a verified technician is assigned.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}, {{3}}) कन्फर्म हो गई है। सेवा समय: {{4}}। सत्यापित टेक्नीशियन तय होते ही आपको सूचना दी जाएगी।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}, {{3}}) निश्चित झाली आहे. सेवा वेळ: {{4}}. सत्यापित टेक्निशियन नेमताच तुम्हाला कळवले जाईल.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `Cancel booking` | `बुकिंग रद्द करें` | `बुकिंग रद्द करा` | Starts customer cancellation flow |

---

## 2. Scheduled Booking / Opening-Hours Reminder

- **Template Name**: `booking_scheduled_reminder`
- **Config Override**: `WHATSAPP_TPL_BOOKING_SCHEDULED_REMINDER` (`quickfix.whatsapp.templates.booking-scheduled-reminder`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `BookingReminderDueEvent` — sent ~30 minutes before a scheduled slot (including off-hours bookings queued for next opening time at `09:00 IST` per `FD-02`).
- **Privacy Guardrail**: No full address or payment figures.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1048` |
| `{{2}}` | Localised sub-service name | `Tap and mixer` |
| `{{3}}` | Upcoming scheduled time window (IST) | `09:00 AM - 10:00 AM IST` |

### Language Versions

- **English (`en`)**
  > Reminder for QuickFix booking {{1}} ({{2}}): your scheduled service window begins at {{3}}. Dispatch will start during operating hours. Reply below if you need to cancel.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}) के लिए रिमाइंडर: आपका निर्धारित समय {{3}} से शुरू होगा। संचालन समय में टेक्नीशियन खोजा जाएगा। रद्द करने के लिए नीचे चुनें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}) साठी स्मरणपत्र: तुमची नियोजित वेळ {{3}} पासून सुरू होईल. कामकाजाच्या वेळेत टेक्निशियन शोधला जाईल. रद्द करण्यासाठी खाली निवडा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `Confirm booking` | `बुकिंग कन्फर्म करें` | `बुकिंग निश्चित करा` | Keeps booking active for dispatch |
| `QUICK_REPLY` | `Cancel booking` | `बुकिंग रद्द करें` | `बुकिंग रद्द करा` | Cancels scheduled booking |

---

## 3. Technician Offer Alert

- **Template Name**: `technician_offer_alert`
- **Config Override**: `WHATSAPP_TPL_TECHNICIAN_OFFER_ALERT` (`quickfix.whatsapp.templates.technician-offer-alert`)
- **Category**: `UTILITY`
- **Recipient**: Technician (eligible, verified, online)
- **Triggering Event**: `DispatchOfferCreatedEvent` — emitted when a dispatch wave selects an eligible online technician (`0–1 km`, `1–2 km`, `2–3 km`, max `5 km`, `15s` configurable window per `FD-12`).
- **Privacy Guardrail**: Shows locality and approximate distance only — **never** exposes customer name, phone number, or full home address before acceptance.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short offer / request reference ID | `OFF-8821` |
| `{{2}}` | Localised sub-service name | `Switch and socket` |
| `{{3}}` | Locality / area name (no full address) | `Azad Nagar` |
| `{{4}}` | Approximate distance from technician | `1.1 km` |
| `{{5}}` | Configured offer expiry window | `15 seconds` |
| URL `{{1}}` | Dynamic portal path suffix (offer ID) | `offer-8821` |

### Language Versions

- **English (`en`)**
  > New QuickFix job offer {{1}}: {{2}} near {{3}} (approx. {{4}} away). Open the Technician Portal within {{5}} to accept or decline this job.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > नया QuickFix जॉब ऑफ़र {{1}}: {{3}} के पास {{2}} (लगभग {{4}} दूर)। स्वीकार या अस्वीकार करने के लिए {{5}} के भीतर टेक्नीशियन पोर्टल खोलें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > नवीन QuickFix कामाची ऑफर {{1}}: {{3}} जवळ {{2}} (अंदाजे {{4}} अंतरावर). स्वीकारण्यासाठी किंवा नाकारण्यासाठी {{5}} मध्ये टेक्निशियन पोर्टल उघडा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | Dynamic URL Target |
| --- | --- | --- | --- | --- |
| `URL` | `Open portal` | `पोर्टल खोलें` | `पोर्टल उघडा` | `https://<tech-portal-domain>/offers/{{1}}` *(sample: `offer-8821`)* |

---

## 4. Technician Assigned (With Live Tracking Link)

- **Template Name**: `technician_assigned_tracking`
- **Config Override**: `WHATSAPP_TPL_TECHNICIAN_ASSIGNED_TRACKING` (`quickfix.whatsapp.templates.technician-assigned-tracking`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `TechnicianAssignedEvent` — emitted immediately after atomic first-valid offer acceptance by a verified technician (customer sees only the assigned technician after acceptance per `FD-07`).
- **Privacy Guardrail**: Shows technician first/display name only (no personal phone number or address). The tracking link uses a short-lived signed booking token (`GB-02` applies until production domain is live).

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Assigned technician first/display name | `Ramesh` |
| `{{3}}` | Localised sub-service name | `Fan repair and installation` |
| URL `{{1}}` | Short-lived signed tracking token suffix | `trk_9f8a7b6c5d4e` |

### Language Versions

- **English (`en`)**
  > Technician {{2}} has been assigned to QuickFix booking {{1}} for {{3}}. Use the link below to view job status and location updates while the technician is en route.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{3}}) के लिए टेक्नीशियन {{2}} तय हो गए हैं। काम की स्थिति और रास्ते का लाइव अपडेट देखने के लिए नीचे दिया लिंक खोलें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{3}}) साठी टेक्निशियन {{2}} यांची नेमणूक झाली आहे. कामाची स्थिती आणि येण्याचा अपडेट पाहण्यासाठी खालील लिंक उघडा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | Dynamic URL Target |
| --- | --- | --- | --- | --- |
| `URL` | `Track arrival` | `लोकेशन देखें` | `लोकेशन पहा` | `https://<tracking-domain>/track/{{1}}` *(sample: `trk_9f8a7b6c5d4e`)* |

---

## 5. Arrival Check-In OTP

- **Template Name**: `arrival_otp_verification`
- **Config Override**: `WHATSAPP_TPL_ARRIVAL_OTP_VERIFICATION` (`quickfix.whatsapp.templates.arrival-otp-verification`)
- **Category**: `UTILITY` *(booking arrival check-in event; see Compliance Note above)*
- **Recipient**: Customer
- **Triggering Event**: `TechnicianArrivedEvent` — emitted when the assigned technician marks `ARRIVED` at the job location and the backend issues a short-lived arrival OTP.
- **Privacy Guardrail**: Contains only booking reference, technician name, short-lived arrival check-in code, and expiry duration.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Assigned technician name | `Ramesh` |
| `{{3}}` | Short-lived numeric arrival check-in code | `4829` |
| `{{4}}` | Expiry duration | `15 minutes` |

### Language Versions

- **English (`en`)**
  > Technician {{2}} has arrived for QuickFix booking {{1}}. Share check-in code {{3}} only after confirming the technician is at your door. This code is valid for {{4}} only.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} के लिए टेक्नीशियन {{2}} पहुँच गए हैं। टेक्नीशियन के दरवाज़े पर होने की पुष्टि के बाद ही चेक-इन कोड {{3}} साझा करें। यह कोड केवल {{4}} के लिए मान्य है।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} साठी टेक्निशियन {{2}} पोहोचले आहेत. टेक्निशियन दाराशी आल्याची खात्री झाल्यावरच चेक-इन कोड {{3}} द्या. हा कोड फक्त {{4}} साठी वैध आहे.

### Buttons

- **None** (keeps check-in notification simple and transactional).

---

## 6. Quote Approval Request

- **Template Name**: `quote_approval_request`
- **Config Override**: `WHATSAPP_TPL_QUOTE_APPROVAL_REQUEST` (`quickfix.whatsapp.templates.quote-approval-request`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `QuoteSubmittedEvent` — emitted when the technician submits an itemised quotation after inspection (work must not start before customer approval).
- **Privacy Guardrail**: Includes only the booking reference, service name, and essential quote summary needed for informed customer approval.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Localised sub-service name | `Fan repair and installation` |
| `{{3}}` | Short itemised summary (labour & materials) | `Labour Rs 450, Capacitor Rs 150` |
| `{{4}}` | Total quoted amount | `Rs 600` |

### Language Versions

- **English (`en`)**
  > Quotation received for QuickFix booking {{1}} ({{2}}). Summary: {{3}}. Total: {{4}}. Please approve before work begins or request a revision below.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}) के लिए कोटेशन प्राप्त हुआ है। विवरण: {{3}}। कुल राशि: {{4}}। काम शुरू होने से पहले मंज़ूर करें या बदलाव माँगें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} ({{2}}) साठी कोटेशन आले आहे. तपशील: {{3}}. एकूण रक्कम: {{4}}. काम सुरू होण्यापूर्वी मंजूर करा किंवा बदल मागा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `Approve quote` | `कोटेशन मंज़ूर करें` | `कोटेशन मंजूर करा` | Locks approved quote & commission snapshot |
| `QUICK_REPLY` | `Request revision` | `बदलाव माँगें` | `बदल मागा` | Marks quote revision requested |

---

## 7. Job Completion Confirmation

- **Template Name**: `job_completion_confirmation`
- **Config Override**: `WHATSAPP_TPL_JOB_COMPLETION_CONFIRMATION` (`quickfix.whatsapp.templates.job-completion-confirmation`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `JobMarkedCompletedEvent` — emitted when the technician marks the job `COMPLETED` and submits the work summary.
- **Privacy Guardrail**: Contains no address and no monetary figure (payment dual-confirmation is handled separately in Template #8).

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Localised sub-service name | `Fan repair and installation` |
| `{{3}}` | Assigned technician name | `Ramesh` |

### Language Versions

- **English (`en`)**
  > Technician {{3}} marked QuickFix booking {{1}} ({{2}}) as completed. Please confirm below that the work is finished, or report an issue for support review.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > टेक्नीशियन {{3}} ने QuickFix बुकिंग {{1}} ({{2}}) को पूरा दर्ज किया है। कृपया नीचे पुष्टि करें कि काम पूरा हो गया है, या समस्या दर्ज करें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > टेक्निशियन {{3}} यांनी QuickFix बुकिंग {{1}} ({{2}}) पूर्ण झाल्याचे नोंदवले आहे. कृपया काम पूर्ण झाल्याची खाली खात्री करा किंवा तक्रार नोंदवा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `Confirm completed` | `काम पूरा कन्फर्म करें` | `काम पूर्ण निश्चित करा` | Records customer completion confirmation |
| `QUICK_REPLY` | `Report issue` | `समस्या दर्ज करें` | `तक्रार नोंदवा` | Opens customer support review |

---

## 8. Direct Payment Confirmation Request

- **Template Name**: `payment_confirmation_request`
- **Config Override**: `WHATSAPP_TPL_PAYMENT_CONFIRMATION_REQUEST` (`quickfix.whatsapp.templates.payment-confirmation-request`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `DirectPaymentReportedEvent` — emitted when the technician records direct Cash or UPI payment received from the customer (`FD-11` dual confirmation; mismatch sets status `DISPUTED`).
- **Privacy Guardrail**: States only the booking reference, reported amount, and method (`Cash` or `UPI`) required for dual confirmation. Never shows technician UPI ID or claims gateway verification.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Direct payment amount reported by technician | `Rs 600` |
| `{{3}}` | Reported direct payment mode (`Cash` or `UPI`) | `UPI` |

### Language Versions

- **English (`en`)**
  > For QuickFix booking {{1}}, the technician reported receiving {{2}} directly via {{3}}. Please confirm if this matches what you paid, or report a mismatch below.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} के लिए टेक्नीशियन ने {{3}} द्वारा सीधे {{2}} प्राप्त होने की जानकारी दर्ज की है। कृपया पुष्टि करें कि यह सही है, या अंतर रिपोर्ट करें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} साठी टेक्निशियनने {{3}} द्वारे थेट {{2}} मिळाल्याचे नोंदवले आहे. तुम्ही भरलेली रक्कम बरोबर असल्यास निश्चित करा किंवा तफावत कळवा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `Confirm payment` | `भुगतान कन्फर्म करें` | `पेमेंट निश्चित करा` | Marks direct payment `CUSTOMER_CONFIRMED` |
| `QUICK_REPLY` | `Report mismatch` | `अंतर रिपोर्ट करें` | `तफावत कळवा` | Marks payment `DISPUTED` & alerts Finance/Ops |

---

## 9. Pending Customer Action Reminder

- **Template Name**: `booking_followup_reminder`
- **Config Override**: `WHATSAPP_TPL_BOOKING_FOLLOWUP_REMINDER` (`quickfix.whatsapp.templates.booking-followup-reminder`)
- **Category**: `UTILITY`
- **Recipient**: Customer
- **Triggering Event**: `PendingActionReminderEvent` — sent when a customer has not yet responded to an open quote approval or direct-payment confirmation prompt.
- **Privacy Guardrail**: Generic pending-action label only; no amounts or addresses.

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Short booking reference ID | `QF-2026-1042` |
| `{{2}}` | Localised pending action label | `payment confirmation` |

### Language Versions

- **English (`en`)**
  > Reminder for QuickFix booking {{1}}: your response is pending for {{2}}. Tap below to review and reply so we can update your booking record.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} के लिए रिमाइंडर: {{2}} पर आपकी पुष्टि लंबित है। बुकिंग रिकॉर्ड अपडेट करने के लिए नीचे टैप करके जवाब दें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix बुकिंग {{1}} साठी स्मरणपत्र: {{2}} साठी तुमची पुष्टी प्रलंबित आहे. बुकिंग नोंद अपडेट करण्यासाठी खाली टॅप करून उत्तर द्या.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | System Action |
| --- | --- | --- | --- | --- |
| `QUICK_REPLY` | `View booking` | `बुकिंग देखें` | `बुकिंग पहा` | Re-sends current pending prompt in session |

---

## 10. Weekly Commission Statement (Technician)

- **Template Name**: `weekly_commission_statement`
- **Config Override**: `WHATSAPP_TPL_WEEKLY_COMMISSION_STATEMENT` (`quickfix.whatsapp.templates.weekly-commission-statement`)
- **Category**: `UTILITY`
- **Recipient**: Technician
- **Triggering Event**: `WeeklyStatementGeneratedEvent` — emitted on the configured statement day (seeded default: Monday after Sunday cut-off; due Wednesday per `FD-10`).
- **Privacy & Pre-Pilot Guardrail**: Never embeds bank account or UPI credentials inside WhatsApp text; links to the authenticated Technician Portal statement view. **Blocked for real money until `GB-01` (official company bank account & UPI ID) is resolved.**

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Weekly statement reference ID | `STMT-2026-W50` |
| `{{2}}` | Statement billing period | `07 Dec - 13 Dec 2026` |
| `{{3}}` | Total undisputed commission due | `Rs 420` |
| `{{4}}` | Configured due date (IST) | `Wed 16 Dec 2026` |
| URL `{{1}}` | Dynamic portal path suffix (statement ID) | `STMT-2026-W50` |

### Language Versions

- **English (`en`)**
  > QuickFix weekly commission statement {{1}} for {{2}} is ready. Amount due: {{3}}. Due date: {{4}}. Open the Technician Portal to view details and submit your UPI UTR after remittance.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix साप्ताहिक कमीशन स्टेटमेंट {{1}} ({{2}} के लिए) तैयार है। देय राशि: {{3}}। अंतिम तिथि: {{4}}। विवरण देखने और भुगतान के बाद UPI UTR दर्ज करने के लिए टेक्नीशियन पोर्टल खोलें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix साप्ताहिक कमिशन स्टेटमेंट {{1}} ({{2}} साठी) तयार आहे. देय रक्कम: {{3}}. अंतिम तारीख: {{4}}. तपशील पाहण्यासाठी आणि भरणा केल्यावर UPI UTR नोंदवण्यासाठी टेक्निशियन पोर्टल उघडा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | Dynamic URL Target |
| --- | --- | --- | --- | --- |
| `URL` | `View statement` | `स्टेटमेंट देखें` | `स्टेटमेंट पहा` | `https://<tech-portal-domain>/earnings/{{1}}` *(sample: `STMT-2026-W50`)* |

---

## 11. Weekly Commission Due / Grace-Period Reminder (Technician)

- **Template Name**: `weekly_commission_reminder`
- **Config Override**: `WHATSAPP_TPL_WEEKLY_COMMISSION_REMINDER` (`quickfix.whatsapp.templates.weekly-commission-reminder`)
- **Category**: `UTILITY`
- **Recipient**: Technician
- **Triggering Event**: `WeeklyRemittanceReminderDueEvent` — emitted before the configured due date (Wednesday) or during the configured grace period (seeded default: `3 days` per `FD-10`).
- **Policy Guardrail (`FD-10`)**: Only sent for unpaid, undisputed balances. Explicitly states that submitting UTR or raising a dispute happens in the Technician Portal; new job offers are never paused automatically without admin review. **Blocked for real money until `GB-01` is resolved.**

### Variables & Sample Values

| Placeholder | Meaning | Sample Value |
| --- | --- | --- |
| `{{1}}` | Weekly statement reference ID | `STMT-2026-W50` |
| `{{2}}` | Remaining unpaid undisputed commission due | `Rs 420` |
| `{{3}}` | Due date or grace-period end date (IST) | `Sat 19 Dec 2026` |
| URL `{{1}}` | Dynamic portal path suffix (statement ID) | `STMT-2026-W50` |

### Language Versions

- **English (`en`)**
  > Reminder for QuickFix statement {{1}}: unpaid balance of {{2}} is pending (by {{3}}). Submit your UPI UTR in the Technician Portal or contact support if any line is disputed.
- **Hindi (`hi` — `NEEDS_REVIEW`)**
  > QuickFix स्टेटमेंट {{1}} के लिए रिमाइंडर: {{2}} की बकाया राशि लंबित है ({{3}} तक)। कृपया टेक्नीशियन पोर्टल में अपना UPI UTR दर्ज करें, या किसी विवाद के लिए सहायता से संपर्क करें।
- **Marathi (`mr` — `NEEDS_REVIEW`)**
  > QuickFix स्टेटमेंट {{1}} साठी स्मरणपत्र: {{2}} ची थकीत रक्कम प्रलंबित आहे ({{3}} पर्यंत). कृपया टेक्निशियन पोर्टलमध्ये तुमचा UPI UTR नोंदवा किंवा कोणत्याही वादासाठी मदतीशी संपर्क साधा.

### Buttons

| Type | English (`en`) | Hindi (`hi`) | Marathi (`mr`) | Dynamic URL Target |
| --- | --- | --- | --- | --- |
| `URL` | `Submit UTR` | `UTR दर्ज करें` | `UTR नोंदवा` | `https://<tech-portal-domain>/earnings/{{1}}` *(sample: `STMT-2026-W50`)* |

---

## Renaming a Template Without a Code Change

If Meta requires you to rename or re-submit a template (for example `booking_confirmed` -> `qf_booking_confirmed_v2`), **do not edit Java code**. Set the corresponding environment variable in `backend/spring-boot/.env` (or your deployment secret/config store) and restart the backend:

```env
WHATSAPP_TPL_BOOKING_CONFIRMED=qf_booking_confirmed_v2
```

Template name validation runs at backend startup (`WhatsAppTemplateProperties` enforces `^[a-z][a-z0-9_]{1,511}$`) so malformed names fail fast before any outbound WhatsApp API call is attempted.
