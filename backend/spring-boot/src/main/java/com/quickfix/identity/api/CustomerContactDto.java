package com.quickfix.identity.api;

import java.util.UUID;

public record CustomerContactDto(UUID customerId, String displayName, String phoneE164, String preferredLanguage) {}
