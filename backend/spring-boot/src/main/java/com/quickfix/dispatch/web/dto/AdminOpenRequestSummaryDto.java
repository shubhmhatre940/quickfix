package com.quickfix.dispatch.web.dto;

import java.time.Instant;
import java.util.UUID;

public record AdminOpenRequestSummaryDto(
        UUID requestId,
        String bookingCode,
        String status,
        String serviceName,
        String localitySummary,
        int currentWave,
        int reassignmentCount,
        UUID assignedTechnicianId,
        String assignedTechnicianName,
        long visitFeePaise,
        Instant createdAt,
        Instant noTechnicianAt) {}
