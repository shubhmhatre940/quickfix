package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class WhatsAppConfigurationValidatorTest {

    @Test
    void allowsEmptyMetaSecretsInLocalAndTestWhenFakeProviderIsActive() {
        WhatsAppConfigProperties fakeCfg = new WhatsAppConfigProperties(
                "fake", "https://graph.facebook.com/v21.0", "", "", "", "", "", false, 5000);
        MockEnvironment localEnv = new MockEnvironment().withProperty("dummy", "1");
        localEnv.setActiveProfiles("local");

        assertThatCode(() -> new WhatsAppConfigurationValidator(fakeCfg, localEnv).validateConfiguration())
                .doesNotThrowAnyException();

        MockEnvironment testEnv = new MockEnvironment();
        testEnv.setActiveProfiles("test");
        assertThatCode(() -> new WhatsAppConfigurationValidator(fakeCfg, testEnv).validateConfiguration())
                .doesNotThrowAnyException();
    }

    @Test
    void failsFastInProductionOrStagingOrMetaModeWhenSecretsAreMissingOrPlaceholder() {
        WhatsAppConfigProperties missingMeta = new WhatsAppConfigProperties(
                "meta",
                "https://graph.facebook.com/v21.0",
                "CHANGE_ME_PHONE_NUMBER_ID",
                "",
                "CHANGE_ME_TOKEN",
                "",
                "CHANGE_ME_VERIFY",
                true,
                5000);
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("production");

        assertThatThrownBy(() -> new WhatsAppConfigurationValidator(missingMeta, prodEnv).validateConfiguration())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WHATSAPP_PHONE_NUMBER_ID")
                .hasMessageContaining("WHATSAPP_ACCESS_TOKEN")
                .hasMessageContaining("WHATSAPP_APP_SECRET")
                .hasMessageContaining("WHATSAPP_WEBHOOK_VERIFY_TOKEN");

        WhatsAppConfigProperties fakeInProd = new WhatsAppConfigProperties(
                "fake", "https://graph.facebook.com/v21.0", "", "", "", "", "", true, 5000);
        assertThatThrownBy(() -> new WhatsAppConfigurationValidator(fakeInProd, prodEnv).validateConfiguration())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be 'meta'");

        MockEnvironment localEnv = new MockEnvironment();
        localEnv.setActiveProfiles("local");
        assertThatThrownBy(() -> new WhatsAppConfigurationValidator(missingMeta, localEnv).validateConfiguration())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("WHATSAPP_ACCESS_TOKEN");
    }

    @Test
    void passesInProductionWithRealValuesAndNeverExposesSecretsInToString() {
        WhatsAppConfigProperties valid = new WhatsAppConfigProperties(
                "meta",
                "https://graph.facebook.com/v21.0",
                "1234567890",
                "9876543210",
                "EAA_LIVE_SECRET_TOKEN_XYZ",
                "META_APP_SECRET_999",
                "VERIFY_TOKEN_888",
                true,
                5000);
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("production");

        assertThatCode(() -> new WhatsAppConfigurationValidator(valid, prodEnv).validateConfiguration())
                .doesNotThrowAnyException();

        String rendered = valid.toString();
        assertThat(rendered)
                .doesNotContain("EAA_LIVE_SECRET_TOKEN_XYZ")
                .doesNotContain("META_APP_SECRET_999")
                .doesNotContain("VERIFY_TOKEN_888")
                .contains("[REDACTED]");
    }
}
