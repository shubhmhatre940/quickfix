package com.quickfix.whatsapp.application;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast on startup when required Meta WhatsApp environment variables are missing
 * in non-local profiles (staging/production) or whenever provider-mode is set to {@code meta}.
 * Permits empty Meta credentials in {@code local} and {@code test} profiles when using the {@code fake} adapter.
 * Never logs any credential or secret value.
 */
@Component
public class WhatsAppConfigurationValidator implements InitializingBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhatsAppConfigurationValidator.class);
    private static final Set<String> LOCAL_OR_TEST_PROFILES = Set.of("local", "test");

    private final WhatsAppConfigProperties config;
    private final Environment environment;

    public WhatsAppConfigurationValidator(WhatsAppConfigProperties config, Environment environment) {
        this.config = config;
        this.environment = environment;
    }

    @Override
    public void afterPropertiesSet() {
        validateConfiguration();
    }

    public void validateConfiguration() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        boolean isLocalOrTest = !activeProfiles.isEmpty()
                && activeProfiles.stream().allMatch(p -> LOCAL_OR_TEST_PROFILES.contains(p.toLowerCase()));

        if (!isLocalOrTest && !config.isMetaMode()) {
            throw new IllegalStateException(
                    "WHATSAPP_PROVIDER_MODE must be 'meta' in non-local profiles (active profiles: "
                            + activeProfiles
                            + ")");
        }

        if (config.isMetaMode() || !isLocalOrTest) {
            List<String> missing = new ArrayList<>();
            checkRequired(missing, "WHATSAPP_API_BASE_URL", config.apiBaseUrl());
            checkRequired(missing, "WHATSAPP_PHONE_NUMBER_ID", config.phoneNumberId());
            checkRequired(missing, "WHATSAPP_BUSINESS_ACCOUNT_ID", config.businessAccountId());
            checkRequired(missing, "WHATSAPP_ACCESS_TOKEN", config.accessToken());
            checkRequired(missing, "WHATSAPP_APP_SECRET", config.appSecret());
            checkRequired(missing, "WHATSAPP_WEBHOOK_VERIFY_TOKEN", config.webhookVerifyToken());
            if (!missing.isEmpty()) {
                throw new IllegalStateException(
                        "Missing or placeholder Meta WhatsApp environment variables: " + String.join(", ", missing));
            }
            LOGGER.info(
                    "WhatsApp Cloud API configuration validated (providerMode=meta, apiBaseUrl={}, phoneNumberIdLen={},"
                            + " wabaIdLen={}, accessTokenLen={}, appSecretLen={}, verifyTokenLen={})",
                    config.apiBaseUrl(),
                    safeLength(config.phoneNumberId()),
                    safeLength(config.businessAccountId()),
                    safeLength(config.accessToken()),
                    safeLength(config.appSecret()),
                    safeLength(config.webhookVerifyToken()));
        } else {
            LOGGER.info("WhatsApp configured in local/test fake adapter mode (providerMode=fake)");
        }
    }

    private int safeLength(String value) {
        return value != null ? value.length() : 0;
    }

    private void checkRequired(List<String> missing, String envName, String value) {
        if (value == null || value.isBlank() || value.trim().startsWith("CHANGE_ME_")) {
            missing.add(envName);
        }
    }
}
