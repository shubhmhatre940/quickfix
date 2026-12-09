package com.quickfix.pricing.web.dto;

import com.quickfix.pricing.api.CancellationActorType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateCancellationPolicyRequest(
        @NotNull CancellationActorType actorType,
        UUID serviceId,
        UUID areaId,
        boolean feeEnabled,
        @Min(0) int freeWindowMinutes,
        @Min(0) int noShowWaitMinutes,
        @Min(0) long lateFeePaise,
        @Min(0) @Max(10000) int lateFeeBpsOfVisitFee,
        @Min(1) Integer techCancelReviewThreshold,
        @Min(1) Integer techCancelReviewWindowDays,
        @NotBlank @Size(min = 5, max = 1000) String notificationText,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
