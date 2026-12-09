package com.quickfix.pricing.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record UpsertVisitFeeRequest(
        UUID areaId,
        @Min(value = 0, message = "Visiting fee must be >= 0 paise") long visitingFeePaise,
        boolean enabled,
        boolean commissionable,
        boolean visitFeeAdjustableInQuote,
        boolean placeholderFee,
        @Size(max = 500) String displayNote,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
