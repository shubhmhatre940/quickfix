package com.quickfix.configpolicy.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateTrackingPresencePolicyRequest(
        @Min(5) @Max(300) int waitingIntervalSeconds,
        @Min(3) @Max(120) int enRouteIntervalSeconds,
        @Min(15) @Max(600) int staleThresholdSeconds,
        @Min(10) @Max(1000) int degradedAccuracyMeters,
        @Min(10) @Max(5000) int maxAcceptableAccuracyMeters,
        @Min(10) @Max(900) int maxTimestampAgeSeconds,
        @Min(0) @Max(120) int maxFutureSkewSeconds,
        @Min(1) @Max(60) int minUpdateIntervalSeconds,
        @Min(0) @Max(500) int minMovementMeters,
        @Min(15) @Max(720) int onlineSessionDurationMinutes,
        @Min(1) @Max(365) int rawLocationRetentionDays,
        @NotBlank @Size(max = 60) String currentAgreementVersion,
        boolean agreementIsPlaceholder,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
