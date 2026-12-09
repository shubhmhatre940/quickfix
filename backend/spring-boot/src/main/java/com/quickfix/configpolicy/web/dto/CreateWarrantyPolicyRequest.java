package com.quickfix.configpolicy.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateWarrantyPolicyRequest(
        UUID serviceId,
        @Min(0) @Max(365) int durationDays,
        @Min(0) @Max(365) int claimWindowDays,
        @NotBlank @Size(min = 5, max = 2000) String coveredScope,
        @NotBlank @Size(min = 5, max = 2000) String exclusions,
        boolean placeholderText,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {}
