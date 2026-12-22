package com.quickfix.dispatch.web.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Pre-acceptance offer payload exposed to a technician. Intentionally omits full street address
 * and customer phone number until the technician wins assignment.
 */
public record TechnicianOfferDto(
        UUID offerId,
        UUID serviceRequestId,
        String bookingCode,
        String serviceName,
        String issueDescription,
        String localitySummary,
        long visitFeePaise,
        boolean visitFeeIsPlaceholder,
        int waveNumber,
        Integer distanceMeters,
        boolean usedLiveGps,
        String status,
        Instant offeredAt,
        Instant expiresAt,
        long remainingSeconds) {}
