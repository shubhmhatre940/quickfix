package com.quickfix.configpolicy.api;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record DispatchPolicyView(
        UUID id,
        int version,
        List<DispatchWaveDto> waves,
        int maxRadiusKm,
        int offerWindowSeconds,
        int batchSize,
        LocalTime operatingStartLocal,
        LocalTime operatingEndLocal,
        String timezone,
        String noTechFallback,
        boolean allowOffersWithoutFreshGps,
        Instant effectiveFrom,
        Instant effectiveTo,
        OperationalApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
