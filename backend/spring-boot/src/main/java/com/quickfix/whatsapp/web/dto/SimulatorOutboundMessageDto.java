package com.quickfix.whatsapp.web.dto;

import java.time.Instant;
import java.util.List;

public record SimulatorOutboundMessageDto(
        String providerMessageId,
        String recipientPhoneE164,
        String kind,
        String bodyText,
        String templateName,
        String languageCode,
        List<OptionDto> options,
        Instant sentAt) {

    public record OptionDto(String id, String title, String description) {}
}
