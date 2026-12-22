package com.quickfix.whatsapp.domain;

import java.util.regex.Pattern;

/**
 * Masks phone numbers (retaining only the last 2 digits) and redacts tokens/secrets from
 * WhatsApp operational logs and provider error summaries.
 */
public final class WhatsAppLogMasker {

    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{8,}");
    private static final Pattern META_TOKEN_PATTERN = Pattern.compile("EAA[A-Za-z0-9_\\-]{10,}");
    private static final Pattern PHONE_DIGITS_PATTERN = Pattern.compile("(\\+?\\d{6,13})(\\d{2})");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");

    private WhatsAppLogMasker() {}

    public static String maskPhone(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return "<unknown>";
        }
        String digits = rawPhone.replaceAll("[^0-9]", "");
        if (digits.length() < 2) {
            return "***";
        }
        return "***" + digits.substring(digits.length() - 2);
    }

    public static String sanitizeErrorText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return "";
        }
        String sanitized = BEARER_PATTERN.matcher(rawText).replaceAll("$1[REDACTED]");
        sanitized = META_TOKEN_PATTERN.matcher(sanitized).replaceAll("[REDACTED_TOKEN]");
        sanitized = PHONE_DIGITS_PATTERN.matcher(sanitized).replaceAll("***$2");
        return WHITESPACE_PATTERN.matcher(sanitized).replaceAll(" ").trim();
    }
}
