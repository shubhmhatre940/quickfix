package com.quickfix.identity.api;

import java.util.UUID;

public record ResolvedWhatsAppSenderDto(
        WhatsAppSenderRole role,
        UUID userId,
        UUID customerId,
        String phoneE164,
        String displayName,
        String preferredLanguage) {}
