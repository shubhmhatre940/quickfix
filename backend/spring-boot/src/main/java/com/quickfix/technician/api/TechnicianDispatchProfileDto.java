package com.quickfix.technician.api;

import java.time.Instant;
import java.util.UUID;

public record TechnicianDispatchProfileDto(
        UUID technicianId,
        String displayName,
        String firstName,
        String phoneE164,
        String preferredLanguage,
        String accountStatus,
        TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        boolean hasVerifiedSkill,
        boolean coversServiceArea,
        Double baseLatitude,
        Double baseLongitude,
        int completedJobsCount,
        int cancelledJobsCount,
        long recentCancellations7d,
        int ratingAvgX100,
        Instant lastOfferedAt,
        Instant lastAssignedAt,
        boolean reliabilityReviewRequired) {}
