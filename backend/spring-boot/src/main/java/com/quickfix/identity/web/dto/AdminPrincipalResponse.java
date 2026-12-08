package com.quickfix.identity.web.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminPrincipalResponse(
        UUID id, String displayName, String role, boolean mfaEnabled, Instant lastLoginAt) {}
