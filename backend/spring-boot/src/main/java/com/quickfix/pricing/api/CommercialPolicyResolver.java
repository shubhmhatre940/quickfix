package com.quickfix.pricing.api;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public interface CommercialPolicyResolver {

    ResolvedCommercialSnapshot resolve(
            UUID serviceId, UUID areaId, UUID technicianId, boolean repeatBooking, Instant atTime);

    ResolvedCommissionDto resolveCommission(
            UUID serviceId, UUID categoryId, UUID technicianId, boolean repeatBooking, Instant atTime);

    ResolvedVisitFeeDto resolveVisitFee(UUID serviceId, UUID areaId, Instant atTime);

    Map<CancellationActorType, ResolvedCancellationDto> resolveCancellationPolicies(
            UUID serviceId, UUID areaId, Instant atTime);
}
