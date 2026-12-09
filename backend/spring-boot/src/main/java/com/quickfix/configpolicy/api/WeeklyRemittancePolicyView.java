package com.quickfix.configpolicy.api;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.UUID;

public record WeeklyRemittancePolicyView(
        UUID id,
        int version,
        DayOfWeek cutoffDay,
        DayOfWeek statementDay,
        DayOfWeek dueDay,
        int gracePeriodDays,
        boolean requireAdminReviewBeforePause,
        boolean excludeDisputedFromPause,
        String officialUpiIdPlaceholder,
        String officialBankNote,
        boolean placeholder,
        Instant effectiveFrom,
        Instant effectiveTo,
        OperationalApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
