package com.quickfix.pricing.api;

import java.time.Instant;
import java.util.UUID;

public record ResolvedCancellationDto(
        UUID policyId,
        int version,
        CancellationActorType actorType,
        UUID serviceId,
        UUID areaId,
        boolean feeEnabled,
        int freeWindowMinutes,
        int noShowWaitMinutes,
        long lateFeePaise,
        int lateFeeBpsOfVisitFee,
        String collectionMode,
        Integer techCancelReviewThreshold,
        Integer techCancelReviewWindowDays,
        String notificationText,
        Instant effectiveFrom,
        Instant effectiveTo) {}
