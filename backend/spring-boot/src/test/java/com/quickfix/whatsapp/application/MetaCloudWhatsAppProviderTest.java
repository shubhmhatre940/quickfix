package com.quickfix.whatsapp.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.domain.WhatsAppLogMasker;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MetaCloudWhatsAppProviderTest {

    private static final String BASE_URL = "https://graph.facebook.com/v21.0";
    private static final String PHONE_NUMBER_ID = "1000200030004000";
    private static final String SYNTHETIC_ACCESS_TOKEN = "EAASyntheticTestTokenValueForUnitTestsOnly99999";

    private MockRestServiceServer server;
    private MetaCloudWhatsAppProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        WhatsAppConfigProperties config = new WhatsAppConfigProperties(
                "meta",
                BASE_URL,
                PHONE_NUMBER_ID,
                "9000800070006000",
                SYNTHETIC_ACCESS_TOKEN,
                "0123456789abcdef0123456789abcdef",
                "synthetic-verify-token-30chars",
                false,
                5000);
        WhatsAppMenuLimitsProperties limits = new WhatsAppMenuLimitsProperties(3, 10, 20, 24, 72, 24, 30, 4, 3, 10);
        provider = new MetaCloudWhatsAppProvider(config, builder, new ObjectMapper(), new WhatsAppMenuBuilder(limits));
    }

    @Test
    void dispatchesReplyButtonsPayloadAndExtractsMessageId() {
        server.expect(requestTo(BASE_URL + "/" + PHONE_NUMBER_ID + "/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + SYNTHETIC_ACCESS_TOKEN))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.to").value("919800004081"))
                .andExpect(jsonPath("$.type").value("interactive"))
                .andExpect(jsonPath("$.interactive.type").value("button"))
                .andExpect(jsonPath("$.interactive.action.buttons[0].reply.id").value("lang_en"))
                .andRespond(withSuccess(
                        "{\"messaging_product\":\"whatsapp\",\"messages\":[{\"id\":\"wamid.test.123\"}]}",
                        MediaType.APPLICATION_JSON));

        OutboundWhatsAppPayload payload = OutboundWhatsAppPayload.replyButtons(
                "[TEST MODE] Welcome",
                List.of(new OutboundWhatsAppPayload.InteractiveOption("lang_en", "English", null)),
                "en");

        WhatsAppProvider.ProviderSendResult result = provider.sendMessage("+919800004081", payload);
        assertThat(result.providerMessageId()).isEqualTo("wamid.test.123");
        server.verify();
    }

    @Test
    void surfacesMetaError131030WithHttpStatusAndMasksPhoneNumbersAndTokens() {
        String metaErrorJson = "{"
                + "\"error\":{"
                + "\"message\":\"(#131030) Recipient phone number +919800004081 not in allowed list for "
                + SYNTHETIC_ACCESS_TOKEN
                + "\","
                + "\"type\":\"OAuthException\","
                + "\"code\":131030,"
                + "\"error_data\":{\"details\":\"Add recipient phone number to recipient list\"}"
                + "}}";
        server.expect(requestTo(BASE_URL + "/" + PHONE_NUMBER_ID + "/messages"))
                .andRespond(
                        withBadRequest().contentType(MediaType.APPLICATION_JSON).body(metaErrorJson));

        OutboundWhatsAppPayload payload = OutboundWhatsAppPayload.text("Hi", "en");

        assertThatThrownBy(() -> provider.sendMessage("+919800004081", payload))
                .isInstanceOf(WhatsAppProviderException.class)
                .satisfies(ex -> {
                    WhatsAppProviderException pex = (WhatsAppProviderException) ex;
                    assertThat(pex.getHttpStatus()).isEqualTo(400);
                    assertThat(pex.getProviderErrorCode()).isEqualTo(131030);
                    assertThat(pex.getSanitizedSummary())
                            .contains("HTTP 400")
                            .contains("meta_code=131030")
                            .contains("***81")
                            .doesNotContain("919800004081")
                            .doesNotContain(SYNTHETIC_ACCESS_TOKEN);
                });
        server.verify();
    }

    @Test
    void surfacesMetaError190ExpiredTokenAnd131047OutsideWindowAnd100InvalidId() {
        String invalidIdBody =
                "{\"error\":{\"message\":\"Unsupported post request\",\"code\":100,\"error_subcode\":33}}";

        // Register all three sequential Meta error expectations up front
        server.expect(requestTo(BASE_URL + "/" + PHONE_NUMBER_ID + "/messages"))
                .andRespond(withUnauthorizedRequest()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Session has expired\",\"code\":190,\"error_subcode\":463}}"));
        server.expect(requestTo(BASE_URL + "/" + PHONE_NUMBER_ID + "/messages"))
                .andRespond(withBadRequest()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"Re-engagement message\",\"code\":131047}}"));
        server.expect(requestTo(BASE_URL + "/" + PHONE_NUMBER_ID + "/messages"))
                .andRespond(
                        withBadRequest().contentType(MediaType.APPLICATION_JSON).body(invalidIdBody));

        // 190 expired access token (HTTP 401)
        assertThatThrownBy(() -> provider.sendMessage("+919800004081", OutboundWhatsAppPayload.text("Hi", "en")))
                .isInstanceOf(WhatsAppProviderException.class)
                .satisfies(ex -> {
                    WhatsAppProviderException pex = (WhatsAppProviderException) ex;
                    assertThat(pex.getHttpStatus()).isEqualTo(401);
                    assertThat(pex.getProviderErrorCode()).isEqualTo(190);
                    assertThat(pex.getProviderErrorSubcode()).isEqualTo(463);
                    assertThat(pex.getSanitizedSummary()).contains("HTTP 401 meta_code=190 subcode=463");
                });

        // 131047 outside 24h window (HTTP 400)
        assertThatThrownBy(() -> provider.sendMessage("+919800004081", OutboundWhatsAppPayload.text("Hi", "en")))
                .isInstanceOf(WhatsAppProviderException.class)
                .satisfies(ex -> {
                    WhatsAppProviderException pex = (WhatsAppProviderException) ex;
                    assertThat(pex.getHttpStatus()).isEqualTo(400);
                    assertThat(pex.getProviderErrorCode()).isEqualTo(131047);
                });

        // 100 wrong phone number ID (HTTP 400)
        assertThatThrownBy(() -> provider.sendMessage("+919800004081", OutboundWhatsAppPayload.text("Hi", "en")))
                .isInstanceOf(WhatsAppProviderException.class)
                .satisfies(ex -> {
                    WhatsAppProviderException pex = (WhatsAppProviderException) ex;
                    assertThat(pex.getHttpStatus()).isEqualTo(400);
                    assertThat(pex.getProviderErrorCode()).isEqualTo(100);
                    assertThat(pex.getProviderErrorSubcode()).isEqualTo(33);
                });
        server.verify();
    }

    @Test
    void masksPhoneNumbersToLastTwoDigitsOnlyAndRedactsTokens() {
        assertThat(WhatsAppLogMasker.maskPhone("+919800004081")).isEqualTo("***81");
        assertThat(WhatsAppLogMasker.maskPhone("16315551181")).isEqualTo("***81");
        assertThat(WhatsAppLogMasker.maskPhone(null)).isEqualTo("<unknown>");
        assertThat(WhatsAppLogMasker.sanitizeErrorText("Bearer " + SYNTHETIC_ACCESS_TOKEN + " for +919800004081"))
                .contains("Bearer [REDACTED]")
                .contains("***81")
                .doesNotContain("98000040")
                .doesNotContain(SYNTHETIC_ACCESS_TOKEN);
    }
}
