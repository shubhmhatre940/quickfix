package com.quickfix.shared.logging;

import java.util.regex.Pattern;

/**
 * Redacts PII (phone numbers, email/UPI identifiers), GPS coordinates, and credentials/tokens
 * before log output is written.
 */
public final class SensitiveDataRedactor {

    private static final String REDACTED = "[REDACTED]";

    private static final Pattern JWT_PATTERN =
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b");

    private static final Pattern BEARER_PATTERN = Pattern.compile("(?i)(Bearer\\s+)[A-Za-z0-9._~+/=-]{8,}");

    private static final Pattern SECRET_KV_PATTERN =
            Pattern.compile("(?i)(\"?(?:password|passwd|secret|totp|otp|token|authorization|cookie|api[_-]?key|utr)\"?"
                    + "\\s*[:=]\\s*\"?)([^\"\\s,;\\}]+)");

    private static final Pattern GPS_KV_PATTERN =
            Pattern.compile("(?i)(\"?(?:lat|latitude|lon|lng|longitude)\"?\\s*[:=]\\s*\"?)(-?\\d{1,3}\\.\\d{2,})");

    private static final Pattern PHONE_E164_PATTERN = Pattern.compile("(?<!\\w)\\+[1-9]\\d{7,14}\\b");

    private static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile("(?<!\\d)[6-9]\\d{9}(?!\\d)");

    private static final Pattern EMAIL_OR_UPI_PATTERN = Pattern.compile("\\b[A-Za-z0-9._%+-]{2,}@[A-Za-z0-9.-]{2,}\\b");

    private SensitiveDataRedactor() {}

    public static String redact(String message) {
        if (message == null || message.isEmpty()) {
            return message;
        }
        String result = JWT_PATTERN.matcher(message).replaceAll(REDACTED);
        result = BEARER_PATTERN.matcher(result).replaceAll("$1" + REDACTED);
        result = SECRET_KV_PATTERN.matcher(result).replaceAll("$1" + REDACTED);
        result = GPS_KV_PATTERN.matcher(result).replaceAll("$1" + REDACTED);
        result = PHONE_E164_PATTERN.matcher(result).replaceAll(REDACTED);
        result = INDIAN_MOBILE_PATTERN.matcher(result).replaceAll(REDACTED);
        result = EMAIL_OR_UPI_PATTERN.matcher(result).replaceAll(REDACTED);
        return result;
    }
}
