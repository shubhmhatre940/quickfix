package com.quickfix.pricing.web.dto;

import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import java.time.Instant;
import java.util.UUID;

public record CancellationPolicyResponse(
        UUID id,
        CancellationActorType actorType,
        UUID serviceId,
        String serviceName,
        UUID areaId,
        String areaName,
        int version,
        boolean feeEnabled,
        int freeWindowMinutes,
        int noShowWaitMinutes,
        long lateFeePaise,
        int lateFeeBpsOfVisitFee,
        String collectionMode,
        Integer techCancelReviewThreshold,
        Integer techCancelReviewWindowDays,
        String notificationText,
        Instant effectiveFrom,
        Instant effectiveTo,
        PolicyApprovalStatus approvalStatus,
        boolean requiresSecondApprover,
        String approvedByName,
        Instant approvedAt,
        String changeReason,
        String changedByName,
        Instant createdAt) {}
