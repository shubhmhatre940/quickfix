package com.quickfix.pricing.api;

import java.time.Instant;
import java.util.UUID;

public record ResolvedCommissionDto(
        UUID ruleId,
        int version,
        CommissionScopeType scopeType,
        int effectiveRateBps,
        int standardRateBps,
        Integer repeatRateBps,
        boolean repeatRateApplied,
        boolean includeVisitFeeInBase,
        boolean includeMaterialsInBase,
        int minAllowedBps,
        int maxAllowedBps,
        Instant effectiveFrom,
        Instant effectiveTo) {}
