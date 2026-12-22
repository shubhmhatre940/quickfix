package com.quickfix.tracking.domain;

import com.quickfix.tracking.api.CustomerTrackingLocationStatus;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads localized customer live-tracking status wording from EN/HI/MR message bundles
 * (matching docs/decision-register.md FD-19). Hindi and Marathi translations are marked
 * NEEDS_REVIEW until native-speaker verification is completed.
 */
public final class CustomerTrackingMessageFormatter {

    private static final Map<String, Properties> BUNDLES = new ConcurrentHashMap<>();

    private CustomerTrackingMessageFormatter() {}

    public static String normalizeLanguage(String lang) {
        if (lang == null || lang.isBlank()) {
            return "en";
        }
        String lower = lang.trim().toLowerCase(Locale.ROOT);
        if (lower.startsWith("hi")) {
            return "hi";
        }
        if (lower.startsWith("mr")) {
            return "mr";
        }
        return "en";
    }

    public static boolean isTranslationNeedsReview(String lang) {
        String normalized = normalizeLanguage(lang);
        return !"en".equals(normalized);
    }

    public static FormattedStatusMessage format(
            String language,
            String bookingStatus,
            CustomerTrackingLocationStatus locationStatus,
            Long minutesSinceUpdate) {
        String lang = normalizeLanguage(language);
        String key;
        Object[] args = new Object[0];
        if (bookingStatus == null
                || "CREATED".equals(bookingStatus)
                || "DISPATCHING".equals(bookingStatus)
                || "OFFERED".equals(bookingStatus)
                || "REASSIGNING".equals(bookingStatus)
                || "SEARCHING".equals(bookingStatus)) {
            key = "tracking.status.before_assignment";
        } else if ("ARRIVED".equals(bookingStatus)) {
            key = "tracking.status.arrived";
        } else if (locationStatus == CustomerTrackingLocationStatus.LIVE) {
            key = "tracking.status.live";
        } else if (locationStatus == CustomerTrackingLocationStatus.STALE
                || locationStatus == CustomerTrackingLocationStatus.DEGRADED) {
            key = "tracking.status.stale";
            long mins = minutesSinceUpdate != null ? Math.max(1L, minutesSinceUpdate) : 1L;
            args = new Object[] {mins};
        } else {
            key = "tracking.status.unavailable";
        }

        String pattern = loadBundle(lang).getProperty(key);
        if (pattern == null) {
            pattern = loadBundle("en").getProperty(key, key);
        }
        String rendered = args.length == 0 ? pattern : MessageFormat.format(pattern, args);
        return new FormattedStatusMessage(key, rendered, lang, isTranslationNeedsReview(lang));
    }

    private static Properties loadBundle(String lang) {
        return BUNDLES.computeIfAbsent(lang, code -> {
            Properties props = new Properties();
            String path = "/i18n/whatsapp_" + code + ".properties";
            try (InputStream is = CustomerTrackingMessageFormatter.class.getResourceAsStream(path)) {
                if (is != null) {
                    props.load(new InputStreamReader(is, StandardCharsets.UTF_8));
                }
            } catch (IOException ignored) {
                // Fallback handled by caller
            }
            return props;
        });
    }

    public record FormattedStatusMessage(String key, String message, String language, boolean translationNeedsReview) {}
}
