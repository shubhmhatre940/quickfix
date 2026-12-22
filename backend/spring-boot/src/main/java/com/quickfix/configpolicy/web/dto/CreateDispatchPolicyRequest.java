package com.quickfix.configpolicy.web.dto;

import com.quickfix.configpolicy.api.DispatchWaveDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public record CreateDispatchPolicyRequest(
        @NotEmpty @Valid List<DispatchWaveDto> waves,
        @Min(1) @Max(50) int maxRadiusKm,
        @Min(5) @Max(300) int offerWindowSeconds,
        @Min(1) @Max(20) int batchSize,
        @NotNull LocalTime operatingStartLocal,
        @NotNull LocalTime operatingEndLocal,
        @NotBlank @Size(max = 64) String timezone,
        @NotBlank @Size(max = 40) String noTechFallback,
        Boolean allowOffersWithoutFreshGps,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        boolean requiresSecondApprover,
        @NotBlank @Size(min = 3, max = 500) String changeReason) {

    public boolean allowOffersWithoutFreshGpsEnabled() {
        return Boolean.TRUE.equals(allowOffersWithoutFreshGps);
    }
}
