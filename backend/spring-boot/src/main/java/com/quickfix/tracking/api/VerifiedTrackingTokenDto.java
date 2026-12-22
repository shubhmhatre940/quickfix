package com.quickfix.tracking.api;

import java.time.Instant;
import java.util.UUID;

public record VerifiedTrackingTokenDto(UUID tokenId, UUID serviceRequestId, Instant expiresAt) {}
