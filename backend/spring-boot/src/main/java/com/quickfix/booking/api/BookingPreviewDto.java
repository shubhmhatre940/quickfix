package com.quickfix.booking.api;

import java.time.Instant;
import java.util.UUID;

public record BookingPreviewDto(
        UUID serviceId,
        UUID categoryId,
        UUID serviceAreaId,
        String serviceName,
        String areaName,
        long visitFeePaise,
        boolean visitFeeAdjustableInQuote,
        boolean visitFeeCommissionable,
        boolean visitFeeIsPlaceholder,
        boolean cancellationFeeEnabled,
        String cancellationSummary,
        boolean outsideOperatingHours,
        Instant nextOpeningSlot,
        String operatingHoursSummary) {}
