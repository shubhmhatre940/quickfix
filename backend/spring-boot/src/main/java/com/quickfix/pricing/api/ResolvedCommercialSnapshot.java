package com.quickfix.pricing.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record ResolvedCommercialSnapshot(
        UUID serviceId,
        UUID categoryId,
        UUID areaId,
        UUID technicianId,
        boolean repeatBooking,
        Instant resolvedAt,
        ResolvedCommissionDto commission,
        ResolvedVisitFeeDto visitFee,
        Map<CancellationActorType, ResolvedCancellationDto> cancellationPolicies) {}
