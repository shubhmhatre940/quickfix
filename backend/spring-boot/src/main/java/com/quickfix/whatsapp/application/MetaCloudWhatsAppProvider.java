package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.domain.WhatsAppLogMasker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Live Meta WhatsApp Cloud API adapter using Spring {@link RestClient}.
 * Reads all credentials exclusively from {@link WhatsAppConfigProperties} and never logs secrets or PII.
 */
@Component
@ConditionalOnProperty(
        prefix = "quickfix.whatsapp",
        name = "provider-mode",
        havingValue = "meta",
        matchIfMissing = true)
public class MetaCloudWhatsAppProvider implements WhatsAppProvider {

    private static final Logger LOGGER = LoggerFactory.getLogger(MetaCloudWhatsAppProvider.class);

    private final WhatsAppConfigProperties config;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final WhatsAppMenuBuilder menuBuilder;

    public MetaCloudWhatsAppProvider(
            WhatsAppConfigProperties config,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            WhatsAppMenuBuilder menuBuilder) {
        this.config = config;
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.menuBuilder = menuBuilder;
    }

    @Override
    public ProviderSendResult sendMessage(String recipientPhoneE164, OutboundWhatsAppPayload payload) {
        menuBuilder.validateMetaCompliance(payload);
        String normalizedTo = recipientPhoneE164.replaceAll("[^0-9]", "");
        String maskedRecipient = WhatsAppLogMasker.maskPhone(recipientPhoneE164);
        Map<String, Object> body = buildMetaRequestBody(normalizedTo, payload);

        String url = stripTrailingSlash(config.apiBaseUrl()) + "/" + config.phoneNumberId() + "/messages";
        try {
            JsonNode response = restClient
                    .post()
                    .uri(url)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            String messageId = response != null
                            && response.has("messages")
                            && response.get("messages").isArray()
                    ? response.get("messages").get(0).path("id").asText("wamid.unknown")
                    : "wamid.unknown";
            LOGGER.info(
                    "Dispatched WhatsApp {} message via Meta Cloud API (recipient={}, messageId={})",
                    payload.kind(),
                    maskedRecipient,
                    messageId);
            return new ProviderSendResult(messageId);
        } catch (RestClientResponseException ex) {
            throw buildMetaHttpException(ex);
        } catch (RestClientException ex) {
            String summary = "Meta transport error: " + ex.getClass().getSimpleName();
            throw new WhatsAppProviderException(0, null, null, summary, ex);
        }
    }

    @Override
    public DownloadedWhatsAppMedia downloadMedia(String mediaId, String declaredContentType) {
        String metaUrl = stripTrailingSlash(config.apiBaseUrl()) + "/" + mediaId;
        JsonNode metadata = restClient
                .get()
                .uri(metaUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                .retrieve()
                .body(JsonNode.class);
        if (metadata == null || !metadata.hasNonNull("url")) {
            throw new IllegalStateException("Meta Graph API did not return a download URL for media");
        }
        String downloadUrl = metadata.get("url").asText();
        String mimeType = metadata.path("mime_type").asText(declaredContentType != null ? declaredContentType : "");
        byte[] bytes = restClient
                .get()
                .uri(downloadUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.accessToken())
                .retrieve()
                .body(byte[].class);
        return new DownloadedWhatsAppMedia(mimeType, bytes != null ? bytes : new byte[0]);
    }

    @Override
    public String adapterName() {
        return "META_CLOUD_API";
    }

    private Map<String, Object> buildMetaRequestBody(String recipientDigits, OutboundWhatsAppPayload payload) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("messaging_product", "whatsapp");
        root.put("recipient_type", "individual");
        root.put("to", recipientDigits);

        switch (payload.kind()) {
            case TEXT -> {
                root.put("type", "text");
                root.put("text", Map.of("preview_url", false, "body", payload.bodyText()));
            }
            case REPLY_BUTTONS -> {
                root.put("type", "interactive");
                List<Map<String, Object>> buttons = new ArrayList<>();
                for (OutboundWhatsAppPayload.InteractiveOption opt : payload.options()) {
                    buttons.add(Map.of("type", "reply", "reply", Map.of("id", opt.id(), "title", opt.title())));
                }
                root.put(
                        "interactive",
                        Map.of(
                                "type", "button",
                                "body", Map.of("text", payload.bodyText()),
                                "action", Map.of("buttons", buttons)));
            }
            case LIST -> {
                root.put("type", "interactive");
                List<Map<String, Object>> rows = new ArrayList<>();
                for (OutboundWhatsAppPayload.InteractiveOption opt : payload.options()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", opt.id());
                    row.put("title", opt.title());
                    if (opt.description() != null && !opt.description().isBlank()) {
                        row.put("description", opt.description());
                    }
                    rows.add(row);
                }
                root.put(
                        "interactive",
                        Map.of(
                                "type", "list",
                                "body", Map.of("text", payload.bodyText()),
                                "action",
                                        Map.of(
                                                "button",
                                                payload.listButtonLabel() != null
                                                        ? payload.listButtonLabel()
                                                        : "Select",
                                                "sections",
                                                List.of(Map.of(
                                                        "title",
                                                        payload.listSectionTitle() != null
                                                                ? payload.listSectionTitle()
                                                                : "Options",
                                                        "rows",
                                                        rows)))));
            }
            case TEMPLATE -> {
                root.put("type", "template");
                Map<String, Object> templateObj = new LinkedHashMap<>();
                templateObj.put("name", payload.templateName());
                templateObj.put("language", Map.of("code", payload.languageCode()));
                if (!payload.templateBodyParams().isEmpty()) {
                    List<Map<String, Object>> params = payload.templateBodyParams().stream()
                            .map(val -> Map.<String, Object>of("type", "text", "text", val))
                            .toList();
                    templateObj.put("components", List.of(Map.of("type", "body", "parameters", params)));
                }
                root.put("template", templateObj);
            }
            default -> throw new IllegalStateException("Unsupported outbound kind: " + payload.kind());
        }
        return root;
    }

    private WhatsAppProviderException buildMetaHttpException(RestClientResponseException ex) {
        int httpStatus = ex.getStatusCode().value();
        Integer metaCode = null;
        Integer metaSubcode = null;
        String metaMessage = "";
        String rawBody = ex.getResponseBodyAsString();
        if (rawBody != null && !rawBody.isBlank()) {
            try {
                JsonNode errorNode = objectMapper.readTree(rawBody).path("error");
                if (errorNode.isObject()) {
                    if (errorNode.has("code") && errorNode.get("code").canConvertToInt()) {
                        metaCode = errorNode.get("code").asInt();
                    }
                    if (errorNode.has("error_subcode")
                            && errorNode.get("error_subcode").canConvertToInt()) {
                        metaSubcode = errorNode.get("error_subcode").asInt();
                    }
                    String msg = errorNode.path("message").asText("");
                    String details =
                            errorNode.path("error_data").path("details").asText("");
                    if (!msg.isBlank()) {
                        metaMessage = msg;
                    } else if (!details.isBlank()) {
                        metaMessage = details;
                    }
                }
            } catch (JsonProcessingException ignored) {
                // Fall back to sanitized status text below
            }
        }
        String sanitizedMessage =
                WhatsAppLogMasker.sanitizeErrorText(metaMessage.isBlank() ? ex.getStatusText() : metaMessage);
        StringBuilder summary = new StringBuilder("HTTP ").append(httpStatus);
        if (metaCode != null) {
            summary.append(" meta_code=").append(metaCode);
        }
        if (metaSubcode != null) {
            summary.append(" subcode=").append(metaSubcode);
        }
        if (!sanitizedMessage.isBlank()) {
            summary.append(": ").append(sanitizedMessage);
        }
        return new WhatsAppProviderException(httpStatus, metaCode, metaSubcode, summary.toString(), ex);
    }

    private String stripTrailingSlash(String baseUrl) {
        if (baseUrl == null) {
            return "";
        }
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }
}
