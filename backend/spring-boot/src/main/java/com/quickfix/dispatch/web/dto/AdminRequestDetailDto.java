package com.quickfix.dispatch.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminRequestDetailDto(
        UUID requestId,
        String bookingCode,
        String status,
        String serviceName,
        String issueDescription,
        String localitySummary,
        String fullAddressLine,
        String landmark,
        String pincode,
        Double latitude,
        Double longitude,
        long visitFeePaise,
        boolean visitFeeIsPlaceholder,
        int currentWave,
        int reassignmentCount,
        UUID assignedTechnicianId,
        String assignedTechnicianName,
        Instant assignedAt,
        Instant enRouteAt,
        Instant arrivedAt,
        Instant noTechnicianAt,
        Instant createdAt,
        List<DispatchRoundDto> rounds,
        List<OfferHistoryDto> offers) {

    public record DispatchRoundDto(
            UUID roundId,
            int roundNumber,
            int waveNumber,
            int minRadiusKm,
            int maxRadiusKm,
            String status,
            int offersSentCount,
            Instant startedAt,
            Instant expiresAt,
            Instant completedAt) {}

    public record OfferHistoryDto(
            UUID offerId,
            UUID dispatchRoundId,
            UUID technicianId,
            String technicianName,
            int waveNumber,
            int rankPosition,
            Integer distanceMeters,
            boolean usedLiveGps,
            String status,
            String responseChannel,
            String declineReason,
            Instant offeredAt,
            Instant expiresAt,
            Instant respondedAt) {}
}
