package com.quickfix.whatsapp.application;

import com.quickfix.whatsapp.api.WhatsAppTemplateKey;
import com.quickfix.whatsapp.api.WhatsAppTemplateResolver;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class ConfigurableWhatsAppTemplateResolver implements WhatsAppTemplateResolver {

    private static final Set<String> SUPPORTED_LANGUAGES = Set.of("en", "hi", "mr");

    private final String defaultLanguage;
    private final Map<WhatsAppTemplateKey, String> templateNames;

    public ConfigurableWhatsAppTemplateResolver(WhatsAppTemplateProperties properties) {
        Objects.requireNonNull(properties, "WhatsAppTemplateProperties must not be null");
        this.defaultLanguage = properties.defaultLanguage().trim().toLowerCase(Locale.ROOT);

        EnumMap<WhatsAppTemplateKey, String> map = new EnumMap<>(WhatsAppTemplateKey.class);
        map.put(WhatsAppTemplateKey.BOOKING_CONFIRMED, properties.bookingConfirmed());
        map.put(WhatsAppTemplateKey.BOOKING_SCHEDULED_REMINDER, properties.bookingScheduledReminder());
        map.put(WhatsAppTemplateKey.TECHNICIAN_OFFER_ALERT, properties.technicianOfferAlert());
        map.put(WhatsAppTemplateKey.TECHNICIAN_ASSIGNED_TRACKING, properties.technicianAssignedTracking());
        map.put(WhatsAppTemplateKey.ARRIVAL_OTP_VERIFICATION, properties.arrivalOtpVerification());
        map.put(WhatsAppTemplateKey.QUOTE_APPROVAL_REQUEST, properties.quoteApprovalRequest());
        map.put(WhatsAppTemplateKey.JOB_COMPLETION_CONFIRMATION, properties.jobCompletionConfirmation());
        map.put(WhatsAppTemplateKey.PAYMENT_CONFIRMATION_REQUEST, properties.paymentConfirmationRequest());
        map.put(WhatsAppTemplateKey.BOOKING_FOLLOWUP_REMINDER, properties.bookingFollowupReminder());
        map.put(WhatsAppTemplateKey.WEEKLY_COMMISSION_STATEMENT, properties.weeklyCommissionStatement());
        map.put(WhatsAppTemplateKey.WEEKLY_COMMISSION_REMINDER, properties.weeklyCommissionReminder());
        this.templateNames = Collections.unmodifiableMap(map);
    }

    @Override
    public String resolveTemplateName(WhatsAppTemplateKey key) {
        Objects.requireNonNull(key, "WhatsAppTemplateKey must not be null");
        String resolved = templateNames.get(key);
        if (resolved == null || resolved.isBlank()) {
            throw new IllegalStateException("No WhatsApp template name configured for key: " + key);
        }
        return resolved;
    }

    @Override
    public String resolveLanguageCode(String preferredLanguage) {
        if (preferredLanguage == null || preferredLanguage.isBlank()) {
            return defaultLanguage;
        }
        String normalized = preferredLanguage.trim().toLowerCase(Locale.ROOT);
        int separatorIdx = Math.min(
                normalized.indexOf('-') >= 0 ? normalized.indexOf('-') : normalized.length(),
                normalized.indexOf('_') >= 0 ? normalized.indexOf('_') : normalized.length());
        String baseLang = normalized.substring(0, separatorIdx);
        return SUPPORTED_LANGUAGES.contains(baseLang) ? baseLang : defaultLanguage;
    }

    @Override
    public Map<WhatsAppTemplateKey, String> allConfiguredTemplates() {
        return templateNames;
    }
}
