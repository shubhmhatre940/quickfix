package com.quickfix.whatsapp.application;

/**
 * Structured exception representing a failed outbound Meta WhatsApp Cloud API call,
 * carrying HTTP status, provider error code/subcode, and a secret/PII-masked summary
 * safe for outbox persistence and operational logs.
 */
public class WhatsAppProviderException extends RuntimeException {

    private final int httpStatus;
    private final Integer providerErrorCode;
    private final Integer providerErrorSubcode;
    private final String sanitizedSummary;

    public WhatsAppProviderException(
            int httpStatus,
            Integer providerErrorCode,
            Integer providerErrorSubcode,
            String sanitizedSummary,
            Throwable cause) {
        super(sanitizedSummary, cause);
        this.httpStatus = httpStatus;
        this.providerErrorCode = providerErrorCode;
        this.providerErrorSubcode = providerErrorSubcode;
        this.sanitizedSummary = sanitizedSummary;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public Integer getProviderErrorCode() {
        return providerErrorCode;
    }

    public Integer getProviderErrorSubcode() {
        return providerErrorSubcode;
    }

    public String getSanitizedSummary() {
        return sanitizedSummary;
    }
}
