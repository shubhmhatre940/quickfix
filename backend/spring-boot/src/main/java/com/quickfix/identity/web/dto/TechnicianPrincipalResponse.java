package com.quickfix.identity.web.dto;

import java.time.Instant;
import java.util.UUID;

public record TechnicianPrincipalResponse(
        UUID id, String displayName, String role, String accountStatus, Instant lastLoginAt) {}
