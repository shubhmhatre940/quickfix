package com.quickfix.identity.api;

import com.quickfix.shared.security.QuickFixRole;
import java.time.Instant;
import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String displayName,
        QuickFixRole role,
        String accountStatus,
        boolean mfaEnabled,
        Instant lastLoginAt) {}
