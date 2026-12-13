package com.quickfix.booking.api;

import java.time.Instant;
import java.util.UUID;

public record BookingRequestDto(
        UUID id,
        String bookingCode,
        UUID customerId,
        UUID serviceId,
        String serviceName,
        String areaName,
        BookingStatus status,
        long visitFeePaise,
        boolean visitFeeIsPlaceholder,
        boolean cancellationFeeEnabled,
        String cancellationSummary,
        Instant scheduledFor,
        boolean outsideOperatingHours,
        int mediaCount,
        Instant createdAt,
        Instant cancelledAt) {}
