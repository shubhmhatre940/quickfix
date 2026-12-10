package com.quickfix.configpolicy.api;

import java.time.Instant;
import java.util.UUID;

public record TrackingPresencePolicyView(
        UUID id,
        int version,
        String trackingModel,
        int waitingIntervalSeconds,
        int enRouteIntervalSeconds,
        int staleThresholdSeconds,
        int degradedAccuracyMeters,
        int maxAcceptableAccuracyMeters,
        int maxTimestampAgeSeconds,
        int maxFutureSkewSeconds,
        int minUpdateIntervalSeconds,
        int minMovementMeters,
        int onlineSessionDurationMinutes,
        int rawLocationRetentionDays,
        String currentAgreementVersion,
        boolean agreementIsPlaceholder,
        Instant effectiveFrom,
        Instant effectiveTo,
        OperationalApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
