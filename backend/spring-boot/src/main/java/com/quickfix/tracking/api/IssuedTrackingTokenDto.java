package com.quickfix.tracking.api;

import java.time.Instant;
import java.util.UUID;

public record IssuedTrackingTokenDto(
        UUID tokenId, UUID serviceRequestId, String rawToken, String trackingUrl, Instant expiresAt) {}
