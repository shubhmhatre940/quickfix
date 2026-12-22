package com.quickfix.whatsapp.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "quickfix.whatsapp")
public record WhatsAppConfigProperties(
        @NotBlank @Pattern(regexp = "^(fake|meta)$", message = "WHATSAPP_PROVIDER_MODE must be fake or meta")
                String providerMode,
        String apiBaseUrl,
        String phoneNumberId,
        String businessAccountId,
        String accessToken,
        String appSecret,
        String webhookVerifyToken,
        boolean asyncProcessing,
        long outboxPollMs) {

    public WhatsAppConfigProperties {
        providerMode = normalizeValue(providerMode);
        apiBaseUrl = normalizeValue(apiBaseUrl);
        phoneNumberId = normalizeValue(phoneNumberId);
        businessAccountId = normalizeValue(businessAccountId);
        accessToken = normalizeValue(accessToken);
        appSecret = normalizeValue(appSecret);
        webhookVerifyToken = normalizeValue(webhookVerifyToken);
    }

    static String normalizeValue(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() >= 2
                && ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                        || (trimmed.startsWith("'") && trimmed.endsWith("'")))) {
            return trimmed.substring(1, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    public boolean isMetaMode() {
        return "meta".equalsIgnoreCase(providerMode);
    }

    @Override
    public String toString() {
        return "WhatsAppConfigProperties[providerMode="
                + providerMode
                + ", apiBaseUrl="
                + apiBaseUrl
                + ", phoneNumberId="
                + (phoneNumberId == null || phoneNumberId.isBlank() ? "<empty>" : "<configured>")
                + ", businessAccountId="
                + (businessAccountId == null || businessAccountId.isBlank() ? "<empty>" : "<configured>")
                + ", accessToken=[REDACTED], appSecret=[REDACTED], webhookVerifyToken=[REDACTED]"
                + ", asyncProcessing="
                + asyncProcessing
                + "]";
    }
}
