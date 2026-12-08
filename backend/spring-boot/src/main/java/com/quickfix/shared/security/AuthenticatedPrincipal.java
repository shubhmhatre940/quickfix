package com.quickfix.shared.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId, String displayName, QuickFixRole role, AuthChannel channel, UUID sessionId) {}
