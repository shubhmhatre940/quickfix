package com.quickfix.configpolicy.api;

import java.time.Instant;
import java.util.UUID;

public record WarrantyPolicyView(
        UUID id,
        UUID serviceId,
        String serviceName,
        int version,
        int durationDays,
        int claimWindowDays,
        String coveredScope,
        String exclusions,
        boolean placeholderText,
        Instant effectiveFrom,
        Instant effectiveTo,
        OperationalApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
