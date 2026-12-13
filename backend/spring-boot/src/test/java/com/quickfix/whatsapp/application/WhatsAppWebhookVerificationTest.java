package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.config.QuickFixWebhookRateLimitProperties;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.security.WebhookRateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class WhatsAppWebhookVerificationTest {

    private static final String EXPECTED_TOKEN = "synthetic-verify-token-30chars";

    @Test
    void normalizesDotEnvWhitespaceCarriageReturnsAndMatchingOuterQuotesSafely() {
        WhatsAppConfigProperties doubleQuoted = new WhatsAppConfigProperties(
                "  meta\r\n",
                " \"https://graph.facebook.com/v21.0\"\r\n",
                " '1234567890' ",
                " 9876543210\r",
                " \"EAA_TEST_ACCESS_TOKEN\"\r\n",
                " 'META_TEST_SECRET'\r\n",
                "  \"" + EXPECTED_TOKEN + "\"\r\n",
                true,
                5000);

        assertThat(doubleQuoted.providerMode()).isEqualTo("meta");
        assertThat(doubleQuoted.apiBaseUrl()).isEqualTo("https://graph.facebook.com/v21.0");
        assertThat(doubleQuoted.phoneNumberId()).isEqualTo("1234567890");
        assertThat(doubleQuoted.businessAccountId()).isEqualTo("9876543210");
        assertThat(doubleQuoted.accessToken()).isEqualTo("EAA_TEST_ACCESS_TOKEN");
        assertThat(doubleQuoted.appSecret()).isEqualTo("META_TEST_SECRET");
        assertThat(doubleQuoted.webhookVerifyToken()).isEqualTo(EXPECTED_TOKEN);

        // Unmatched quotes or internal quotes must not be stripped
        assertThat(WhatsAppConfigProperties.normalizeValue("\"only-leading")).isEqualTo("\"only-leading");
        assertThat(WhatsAppConfigProperties.normalizeValue("inner\"quote")).isEqualTo("inner\"quote");
        assertThat(WhatsAppConfigProperties.normalizeValue(null)).isNull();
    }

    @Test
    void acceptsValidTokenAndRejectsInvalidWhitespacePaddedAndMissingParameters() {
        WhatsAppConfigProperties config = new WhatsAppConfigProperties(
                "meta",
                "https://graph.facebook.com/v21.0",
                "1234567890",
                "9876543210",
                "EAA_TEST_ACCESS_TOKEN",
                "META_TEST_SECRET",
                " " + EXPECTED_TOKEN + "\r\n",
                false,
                5000);
        WhatsAppWebhookService service = new WhatsAppWebhookService(
                config,
                new WebhookRateLimiter(new QuickFixWebhookRateLimitProperties(60, 60)),
                null,
                null,
                null,
                null,
                Runnable::run);

        // Exact valid token echoes hub.challenge verbatim
        assertThat(service.verifySubscription("subscribe", EXPECTED_TOKEN, "12345", "127.0.0.1"))
                .isEqualTo("12345");

        // Invalid token -> 403 INVALID_WEBHOOK_VERIFY_TOKEN
        assertThatThrownBy(() -> service.verifySubscription("subscribe", "wrong-token", "12345", "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getCode()).isEqualTo("INVALID_WEBHOOK_VERIFY_TOKEN");
                });

        // Token with surrounding whitespace on incoming query parameter MUST be rejected (no silent trim)
        for (String padded : new String[] {" " + EXPECTED_TOKEN, EXPECTED_TOKEN + " ", " " + EXPECTED_TOKEN + " "}) {
            assertThatThrownBy(() -> service.verifySubscription("subscribe", padded, "12345", "127.0.0.1"))
                    .isInstanceOf(ApiException.class)
                    .satisfies(ex -> {
                        ApiException apiEx = (ApiException) ex;
                        assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                        assertThat(apiEx.getCode()).isEqualTo("INVALID_WEBHOOK_VERIFY_TOKEN");
                    });
        }

        // Wrong hub.mode -> 403
        assertThatThrownBy(() -> service.verifySubscription("unsubscribe", EXPECTED_TOKEN, "12345", "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        // Missing query parameters (e.g., direct browser visit) -> clear 403 error message
        assertThatThrownBy(() -> service.verifySubscription(null, null, null, "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getCode()).isEqualTo("INVALID_WEBHOOK_VERIFY_TOKEN");
                    assertThat(apiEx.getMessage()).contains("hub.mode").contains("hub.verify_token");
                });
    }

    @Test
    void reportsClearErrorWhenBackendVerifyTokenIsNotConfigured() {
        WhatsAppConfigProperties unconfigured = new WhatsAppConfigProperties(
                "fake", "https://graph.facebook.com/v21.0", "", "", "", "", "", false, 5000);
        WhatsAppWebhookService service = new WhatsAppWebhookService(
                unconfigured,
                new WebhookRateLimiter(new QuickFixWebhookRateLimitProperties(60, 60)),
                null,
                null,
                null,
                null,
                Runnable::run);

        assertThatThrownBy(() -> service.verifySubscription("subscribe", EXPECTED_TOKEN, "12345", "127.0.0.1"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getCode()).isEqualTo("INVALID_WEBHOOK_VERIFY_TOKEN");
                    assertThat(apiEx.getMessage()).contains("not configured");
                });
    }
}
