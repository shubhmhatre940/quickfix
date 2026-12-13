package com.quickfix.whatsapp.application;

import com.quickfix.whatsapp.domain.OutboxMessageKind;
import java.util.List;

/**
 * Structured provider-neutral outbound WhatsApp message payload serialised in the outbox.
 */
public record OutboundWhatsAppPayload(
        OutboxMessageKind kind,
        String bodyText,
        String listButtonLabel,
        String listSectionTitle,
        List<InteractiveOption> options,
        String templateName,
        String languageCode,
        List<String> templateBodyParams) {

    public record InteractiveOption(String id, String title, String description) {}

    public String kindName() {
        return kind != null ? kind.name() : "TEXT";
    }

    public static OutboundWhatsAppPayload text(String bodyText, String languageCode) {
        return new OutboundWhatsAppPayload(
                OutboxMessageKind.TEXT, bodyText, null, null, List.of(), null, languageCode, List.of());
    }

    public static OutboundWhatsAppPayload replyButtons(
            String bodyText, List<InteractiveOption> buttons, String languageCode) {
        return new OutboundWhatsAppPayload(
                OutboxMessageKind.REPLY_BUTTONS, bodyText, null, null, buttons, null, languageCode, List.of());
    }

    public static OutboundWhatsAppPayload list(
            String bodyText,
            String listButtonLabel,
            String listSectionTitle,
            List<InteractiveOption> rows,
            String languageCode) {
        return new OutboundWhatsAppPayload(
                OutboxMessageKind.LIST,
                bodyText,
                listButtonLabel,
                listSectionTitle,
                rows,
                null,
                languageCode,
                List.of());
    }

    public static OutboundWhatsAppPayload template(
            String templateName, String languageCode, List<String> bodyParams, String renderedFallbackText) {
        return new OutboundWhatsAppPayload(
                OutboxMessageKind.TEMPLATE,
                renderedFallbackText,
                null,
                null,
                List.of(),
                templateName,
                languageCode,
                bodyParams != null ? bodyParams : List.of());
    }
}
