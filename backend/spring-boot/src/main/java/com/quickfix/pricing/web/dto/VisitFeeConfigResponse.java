package com.quickfix.pricing.web.dto;

import com.quickfix.pricing.api.PolicyApprovalStatus;
import java.time.Instant;
import java.util.UUID;

public record VisitFeeConfigResponse(
        UUID id,
        UUID serviceId,
        String serviceName,
        UUID areaId,
        String areaName,
        int version,
        long visitingFeePaise,
        boolean enabled,
        boolean commissionable,
        boolean visitFeeAdjustableInQuote,
        boolean placeholderFee,
        String displayNote,
        Instant effectiveFrom,
        Instant effectiveTo,
        PolicyApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
