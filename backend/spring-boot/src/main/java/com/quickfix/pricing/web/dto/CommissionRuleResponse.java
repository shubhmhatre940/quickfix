package com.quickfix.pricing.web.dto;

import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import java.time.Instant;
import java.util.UUID;

public record CommissionRuleResponse(
        UUID id,
        CommissionScopeType scopeType,
        UUID scopeCategoryId,
        String scopeCategoryName,
        UUID scopeServiceId,
        String scopeServiceName,
        UUID scopeTechnicianId,
        String scopeTechnicianName,
        int version,
        int rateBps,
        int minAllowedBps,
        int maxAllowedBps,
        Integer repeatRateBps,
        boolean includeVisitFeeInBase,
        boolean includeMaterialsInBase,
        Instant effectiveFrom,
        Instant effectiveTo,
        PolicyApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
