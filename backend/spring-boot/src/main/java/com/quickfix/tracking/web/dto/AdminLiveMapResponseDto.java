package com.quickfix.tracking.web.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminLiveMapResponseDto(
        Instant generatedAt,
        int staleThresholdSeconds,
        int onlineCount,
        int liveCount,
        int degradedCount,
        int staleCount,
        int openRequestsCount,
        int noTechnicianAlertsCount,
        List<AdminMapTechnicianDto> technicians,
        List<AdminMapRequestDto> openRequests) {

    public record AdminMapTechnicianDto(
            UUID technicianId,
            String displayName,
            boolean online,
            String presenceStatus,
            String locationState,
            String locationMode,
            boolean stale,
            Double latitude,
            Double longitude,
            Float accuracyMeters,
            Instant lastUpdatedAt,
            Instant onlineUntil) {}

    public record AdminMapRequestDto(
            UUID requestId,
            String bookingCode,
            String serviceName,
            String status,
            int currentWave,
            int reassignmentCount,
            String localitySummary,
            Double latitude,
            Double longitude,
            UUID assignedTechnicianId,
            String assignedTechnicianName,
            long visitFeePaise,
            Instant createdAt,
            Instant noTechnicianAt) {}
}
