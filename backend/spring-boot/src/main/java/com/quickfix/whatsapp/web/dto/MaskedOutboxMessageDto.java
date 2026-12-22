package com.quickfix.whatsapp.web.dto;

import java.time.Instant;
import java.util.UUID;

public record MaskedOutboxMessageDto(
        UUID id,
        String recipientMasked,
        String messageKind,
        String templateKey,
        String languageCode,
        String status,
        String bodyText,
        Instant createdAt,
        Instant sentAt) {}
