package com.quickfix.dispatch.domain;

import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Enforces all 9 Section 6.1 technician eligibility criteria and FD-18 fresh-GPS offer policy.
 */
@Component
public class DefaultTechnicianEligibilityEvaluator implements TechnicianEligibilityEvaluator {

    @Override
    public EligibilityDecision evaluate(DispatchCandidateContext c, boolean allowOffersWithoutFreshGps, Instant now) {
        List<EligibilityFailureReason> failures = new ArrayList<>();

        // 1. Account ACTIVE
        if (c.accountStatus() == null || !"ACTIVE".equalsIgnoreCase(c.accountStatus())) {
            failures.add(EligibilityFailureReason.ACCOUNT_NOT_ACTIVE);
        }

        // 2. Technician APPROVED & active (not PENDING, REJECTED, or SUSPENDED)
        if (c.verificationStatus() != TechnicianVerificationStatus.APPROVED || !c.activeStatus()) {
            failures.add(EligibilityFailureReason.TECHNICIAN_NOT_APPROVED_OR_INACTIVE);
        }

        // 3. Verified skill for the requested service
        if (!c.hasVerifiedSkill()) {
            failures.add(EligibilityFailureReason.SKILL_NOT_VERIFIED);
        }

        // 4. Valid non-expired online session
        if (!c.online() || c.onlineUntil() == null || !c.onlineUntil().isAfter(now)) {
            failures.add(EligibilityFailureReason.ONLINE_SESSION_INVALID);
        }

        // 5. Presence status is AVAILABLE (not OFFLINE, BUSY, PAUSED, LOCATION_STALE, SUSPENDED)
        if (c.presenceStatus() != PresenceStatus.AVAILABLE) {
            failures.add(EligibilityFailureReason.PRESENCE_NOT_AVAILABLE);
        }

        // 6. Inside service area coverage
        if (!c.coversServiceArea()) {
            failures.add(EligibilityFailureReason.OUTSIDE_SERVICE_AREA);
        }

        // 7. Location fresh per policy (FD-18: stale/missing GPS rejected unless admin flag enabled)
        boolean hasUsableFreshGps = c.locationFresh()
                && (c.locationState() == LocationState.LIVE || c.locationState() == LocationState.DEGRADED);
        if (!allowOffersWithoutFreshGps && !hasUsableFreshGps) {
            failures.add(EligibilityFailureReason.LOCATION_STALE_OR_MISSING);
        }

        // 8. No incompatible active job
        if (c.hasActiveAssignedJob()) {
            failures.add(EligibilityFailureReason.HAS_ACTIVE_JOB);
        }

        // 9. Has not already declined, expired, lost, or cancelled an offer for this request
        if (c.previouslyExcludedForRequest()) {
            failures.add(EligibilityFailureReason.PREVIOUSLY_EXCLUDED_FOR_REQUEST);
        }

        return new EligibilityDecision(failures.isEmpty(), List.copyOf(failures));
    }
}
