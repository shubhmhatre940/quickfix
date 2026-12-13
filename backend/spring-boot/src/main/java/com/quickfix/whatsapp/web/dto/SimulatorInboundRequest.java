package com.quickfix.whatsapp.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record SimulatorInboundRequest(
        String eventId,
        @NotBlank @Pattern(regexp = "^\\+[1-9]\\d{7,14}$", message = "Phone must be in E.164 format")
                String senderPhoneE164,
        String profileName,
        String kind,
        String text,
        String interactiveId,
        String mediaId,
        String mediaMimeType,
        Double latitude,
        Double longitude,
        String locationName,
        String locationAddress) {}
