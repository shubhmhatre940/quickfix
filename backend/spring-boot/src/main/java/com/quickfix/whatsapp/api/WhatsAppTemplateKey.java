package com.quickfix.whatsapp.api;

/**
 * Logical identifiers for transactional Meta WhatsApp UTILITY templates.
 * Concrete Meta template names are never hardcoded in business code; they are
 * resolved from configuration via {@link WhatsAppTemplateResolver}.
 */
public enum WhatsAppTemplateKey {
    BOOKING_CONFIRMED,
    BOOKING_SCHEDULED_REMINDER,
    TECHNICIAN_OFFER_ALERT,
    TECHNICIAN_ASSIGNED_TRACKING,
    ARRIVAL_OTP_VERIFICATION,
    QUOTE_APPROVAL_REQUEST,
    JOB_COMPLETION_CONFIRMATION,
    PAYMENT_CONFIRMATION_REQUEST,
    BOOKING_FOLLOWUP_REMINDER,
    WEEKLY_COMMISSION_STATEMENT,
    WEEKLY_COMMISSION_REMINDER
}
