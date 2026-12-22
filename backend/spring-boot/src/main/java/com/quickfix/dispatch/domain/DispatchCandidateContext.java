package com.quickfix.dispatch.domain;

import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Pure domain snapshot of a candidate technician evaluated against Section 6.1 eligibility rules
 * and Section 6.2 ranking tie-breakers. Keeps domain logic decoupled from repositories.
 */
public record DispatchCandidateContext(
        UUID technicianId,
        String displayName,
        String phoneE164,
        String preferredLanguage,
        String accountStatus,
        TechnicianVerificationStatus verificationStatus,
        boolean activeStatus,
        boolean hasVerifiedSkill,
        boolean coversServiceArea,
        boolean online,
        Instant onlineUntil,
        PresenceStatus presenceStatus,
        LocationState locationState,
        boolean locationFresh,
        Integer freshPostGisDistanceMeters,
        Double baseLatitude,
        Double baseLongitude,
        boolean hasActiveAssignedJob,
        boolean previouslyExcludedForRequest,
        long recentCancellations7d,
        int ratingAvgX100,
        boolean reliabilityReviewRequired,
        Instant lastOfferedAt,
        Instant lastAssignedAt) {}
