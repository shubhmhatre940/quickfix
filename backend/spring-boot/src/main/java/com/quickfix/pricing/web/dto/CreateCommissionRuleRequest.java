package com.quickfix.pricing.web.dto;

import com.quickfix.pricing.api.CommissionScopeType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateCommissionRuleRequest(
        @NotNull CommissionScopeType scopeType,
        UUID scopeCategoryId,
        UUID scopeServiceId,
        UUID scopeTechnicianId,
        @Min(0) @Max(10000) int rateBps,
        @Min(0) @Max(10000) Integer minAllowedBps,
        @Min(0) @Max(10000) Integer maxAllowedBps,
        @Min(0) @Max(10000) Integer repeatRateBps,
        boolean includeVisitFeeInBase,
        boolean includeMaterialsInBase,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
