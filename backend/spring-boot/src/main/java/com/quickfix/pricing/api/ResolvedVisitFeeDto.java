package com.quickfix.pricing.api;

import java.time.Instant;
import java.util.UUID;

public record ResolvedVisitFeeDto(
        UUID configId,
        int version,
        UUID serviceId,
        UUID areaId,
        long visitingFeePaise,
        boolean enabled,
        boolean commissionable,
        boolean visitFeeAdjustableInQuote,
        boolean placeholderFee,
        String displayNote,
        Instant effectiveFrom,
        Instant effectiveTo) {}
