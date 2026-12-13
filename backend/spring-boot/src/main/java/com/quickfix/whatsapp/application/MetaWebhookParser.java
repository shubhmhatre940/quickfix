package com.quickfix.whatsapp.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickfix.whatsapp.domain.WebhookEventType;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Pure Meta WhatsApp Cloud API webhook payload parser.
 * Isolated from booking, pricing, and conversation state logic.
 */
@Component
public class MetaWebhookParser {

    private final ObjectMapper objectMapper;

    public MetaWebhookParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<ParsedWebhookEvent> parse(byte[] rawPayload) {
        JsonNode root;
        try {
            root = objectMapper.readTree(rawPayload);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Malformed WhatsApp webhook JSON payload", ex);
        }

        List<ParsedWebhookEvent> events = new ArrayList<>();
        JsonNode entries = root.path("entry");
        if (!entries.isArray()) {
            return events;
        }

        for (JsonNode entry : entries) {
            JsonNode changes = entry.path("changes");
            if (!changes.isArray()) {
                continue;
            }
            for (JsonNode change : changes) {
                JsonNode value = change.path("value");
                Map<String, String> contactNames = extractContactNames(value.path("contacts"));
                parseMessages(value.path("messages"), contactNames, events);
                parseStatuses(value.path("statuses"), events);
            }
        }
        return events;
    }

    private Map<String, String> extractContactNames(JsonNode contacts) {
        Map<String, String> names = new HashMap<>();
        if (!contacts.isArray()) {
            return names;
        }
        for (JsonNode contact : contacts) {
            String waId = contact.path("wa_id").asText("");
            String name = contact.path("profile").path("name").asText("");
            if (!waId.isBlank() && !name.isBlank()) {
                names.put(normalizeDigits(waId), name);
            }
        }
        return names;
    }

    private void parseMessages(JsonNode messages, Map<String, String> contactNames, List<ParsedWebhookEvent> events) {
        if (!messages.isArray()) {
            return;
        }
        for (JsonNode msg : messages) {
            String messageId = msg.path("id").asText("");
            String fromRaw = msg.path("from").asText("");
            if (messageId.isBlank() || fromRaw.isBlank()) {
                continue;
            }
            String digits = normalizeDigits(fromRaw);
            String phoneE164 = "+" + digits;
            String profileName = contactNames.get(digits);
            Instant ts = parseEpochSeconds(msg.path("timestamp").asText(""));
            String type = msg.path("type").asText("unknown").toLowerCase();

            InboundMessagePayload inbound =
                    switch (type) {
                        case "text" -> new InboundMessagePayload(
                                "TEXT",
                                msg.path("text").path("body").asText(""),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null);
                        case "interactive" -> parseInteractive(msg.path("interactive"));
                        case "button" -> new InboundMessagePayload(
                                "INTERACTIVE",
                                msg.path("button").path("text").asText(""),
                                msg.path("button").path("payload").asText(""),
                                null,
                                null,
                                null,
                                null,
                                null,
                                null);
                        case "image" -> new InboundMessagePayload(
                                "IMAGE",
                                msg.path("image").path("caption").asText(""),
                                null,
                                msg.path("image").path("id").asText(""),
                                msg.path("image").path("mime_type").asText("image/jpeg"),
                                null,
                                null,
                                null,
                                null);
                        case "video" -> new InboundMessagePayload(
                                "VIDEO",
                                msg.path("video").path("caption").asText(""),
                                null,
                                msg.path("video").path("id").asText(""),
                                msg.path("video").path("mime_type").asText("video/mp4"),
                                null,
                                null,
                                null,
                                null);
                        case "location" -> new InboundMessagePayload(
                                "LOCATION",
                                null,
                                null,
                                null,
                                null,
                                msg.path("location").has("latitude")
                                        ? msg.path("location").path("latitude").asDouble()
                                        : null,
                                msg.path("location").has("longitude")
                                        ? msg.path("location").path("longitude").asDouble()
                                        : null,
                                msg.path("location").path("name").asText(null),
                                msg.path("location").path("address").asText(null));
                        default -> new InboundMessagePayload(
                                "UNSUPPORTED", null, null, null, null, null, null, null, null);
                    };

            events.add(new ParsedWebhookEvent(
                    messageId, WebhookEventType.MESSAGE, phoneE164, profileName, ts, inbound, null));
        }
    }

    private InboundMessagePayload parseInteractive(JsonNode interactive) {
        String subType = interactive.path("type").asText("").toLowerCase();
        if ("button_reply".equals(subType)) {
            JsonNode reply = interactive.path("button_reply");
            return new InboundMessagePayload(
                    "INTERACTIVE",
                    reply.path("title").asText(""),
                    reply.path("id").asText(""),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);
        }
        if ("list_reply".equals(subType)) {
            JsonNode reply = interactive.path("list_reply");
            return new InboundMessagePayload(
                    "INTERACTIVE",
                    reply.path("title").asText(""),
                    reply.path("id").asText(""),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);
        }
        return new InboundMessagePayload("UNSUPPORTED", null, null, null, null, null, null, null, null);
    }

    private void parseStatuses(JsonNode statuses, List<ParsedWebhookEvent> events) {
        if (!statuses.isArray()) {
            return;
        }
        for (JsonNode status : statuses) {
            String messageId = status.path("id").asText("");
            String statusValue = status.path("status").asText("");
            String rawTs = status.path("timestamp").asText("");
            if (messageId.isBlank() || statusValue.isBlank()) {
                continue;
            }
            String providerEventId = "status:" + messageId + ":" + statusValue + ":" + rawTs;
            Instant ts = parseEpochSeconds(rawTs);
            String recipientRaw = status.path("recipient_id").asText("");
            String phoneE164 = recipientRaw.isBlank() ? null : "+" + normalizeDigits(recipientRaw);
            events.add(new ParsedWebhookEvent(
                    providerEventId,
                    WebhookEventType.STATUS,
                    phoneE164,
                    null,
                    ts,
                    null,
                    new DeliveryStatusPayload(messageId, statusValue, ts)));
        }
    }

    private Instant parseEpochSeconds(String raw) {
        if (raw == null || raw.isBlank()) {
            return Instant.now();
        }
        try {
            return Instant.ofEpochSecond(Long.parseLong(raw.trim()));
        } catch (NumberFormatException ex) {
            return Instant.now();
        }
    }

    private String normalizeDigits(String raw) {
        return raw.replaceAll("[^0-9]", "");
    }

    public record ParsedWebhookEvent(
            String providerEventId,
            WebhookEventType eventType,
            String senderPhoneE164,
            String profileName,
            Instant eventTimestamp,
            InboundMessagePayload message,
            DeliveryStatusPayload deliveryStatus) {}

    public record InboundMessagePayload(
            String kind,
            String text,
            String interactiveId,
            String mediaId,
            String mediaMimeType,
            Double latitude,
            Double longitude,
            String locationName,
            String locationAddress) {}

    public record DeliveryStatusPayload(String providerMessageId, String status, Instant timestamp) {}
}
