package com.quickfix.identity.api;

import java.time.Instant;
import java.util.UUID;

public record TechnicianIdentityDto(
        UUID userId,
        String phoneE164,
        String displayName,
        String accountStatus,
        Instant lastLoginAt,
        Instant createdAt) {}
