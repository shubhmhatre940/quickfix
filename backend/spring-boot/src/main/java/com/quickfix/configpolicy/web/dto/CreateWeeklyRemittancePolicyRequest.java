package com.quickfix.configpolicy.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.Instant;

public record CreateWeeklyRemittancePolicyRequest(
        @NotNull DayOfWeek cutoffDay,
        @NotNull DayOfWeek statementDay,
        @NotNull DayOfWeek dueDay,
        @Min(0) @Max(30) int gracePeriodDays,
        boolean requireAdminReviewBeforePause,
        boolean excludeDisputedFromPause,
        @NotBlank @Size(max = 120) String officialUpiIdPlaceholder,
        @NotBlank @Size(min = 5, max = 1000) String officialBankNote,
        boolean placeholder,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
