package com.quickfix.dispatch.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TechnicianEligibilityEvaluatorTest {

    private static final Instant NOW = Instant.parse("2026-12-22T06:00:00Z");
    private final TechnicianEligibilityEvaluator evaluator = new DefaultTechnicianEligibilityEvaluator();

    @Test
    void acceptsFullyEligibleTechnicianWithFreshGps() {
        EligibilityDecision decision = evaluator.evaluate(validCandidate(), false, NOW);
        assertThat(decision.eligible()).isTrue();
        assertThat(decision.failedRules()).isEmpty();
    }

    @Test
    void rejectsInactiveUserAccount() {
        DispatchCandidateContext c =
                with(validCandidate(), "LOCKED", null, null, null, null, null, null, null, null, null, null, null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.ACCOUNT_NOT_ACTIVE);
    }

    @Test
    void rejectsUnapprovedOrSuspendedTechnician() {
        DispatchCandidateContext c = with(
                validCandidate(),
                null,
                TechnicianVerificationStatus.SUSPENDED,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules())
                .containsExactly(EligibilityFailureReason.TECHNICIAN_NOT_APPROVED_OR_INACTIVE);
    }

    @Test
    void rejectsUnverifiedServiceSkill() {
        DispatchCandidateContext c =
                with(validCandidate(), null, null, null, false, null, null, null, null, null, null, null, null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.SKILL_NOT_VERIFIED);
    }

    @Test
    void rejectsExpiredOnlineSession() {
        DispatchCandidateContext c = with(
                validCandidate(),
                null,
                null,
                null,
                null,
                null,
                true,
                NOW.minusSeconds(10),
                null,
                null,
                null,
                null,
                null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.ONLINE_SESSION_INVALID);
    }

    @Test
    void rejectsPresenceStatusOtherThanAvailable() {
        DispatchCandidateContext c = with(
                validCandidate(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                PresenceStatus.BUSY,
                null,
                null,
                null,
                null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.PRESENCE_NOT_AVAILABLE);
    }

    @Test
    void rejectsTechnicianOutsideServiceAreaCoverage() {
        DispatchCandidateContext c =
                with(validCandidate(), null, null, null, null, false, null, null, null, null, null, null, null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.OUTSIDE_SERVICE_AREA);
    }

    @Test
    void rejectsStaleOrMissingGpsWhenPolicyFlagIsFalseButAllowsWhenFlagIsTrue() {
        DispatchCandidateContext stale = with(
                validCandidate(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LocationState.STALE,
                false,
                null,
                null);
        EligibilityDecision blocked = evaluator.evaluate(stale, false, NOW);
        assertThat(blocked.eligible()).isFalse();
        assertThat(blocked.failedRules()).containsExactly(EligibilityFailureReason.LOCATION_STALE_OR_MISSING);

        EligibilityDecision permittedByPolicy = evaluator.evaluate(stale, true, NOW);
        assertThat(permittedByPolicy.eligible()).isTrue();
    }

    @Test
    void rejectsTechnicianWithIncompatibleActiveJob() {
        DispatchCandidateContext c =
                with(validCandidate(), null, null, null, null, null, null, null, null, null, null, true, null);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.HAS_ACTIVE_JOB);
    }

    @Test
    void rejectsTechnicianPreviouslyDeclinedExpiredOrCancelledForRequest() {
        DispatchCandidateContext c =
                with(validCandidate(), null, null, null, null, null, null, null, null, null, null, null, true);
        EligibilityDecision decision = evaluator.evaluate(c, false, NOW);
        assertThat(decision.eligible()).isFalse();
        assertThat(decision.failedRules()).containsExactly(EligibilityFailureReason.PREVIOUSLY_EXCLUDED_FOR_REQUEST);
    }

    private DispatchCandidateContext validCandidate() {
        return new DispatchCandidateContext(
                UUID.randomUUID(),
                "Test Tech",
                "+919000050001",
                "en",
                "ACTIVE",
                TechnicianVerificationStatus.APPROVED,
                true,
                true,
                true,
                true,
                NOW.plusSeconds(3600),
                PresenceStatus.AVAILABLE,
                LocationState.LIVE,
                true,
                400,
                19.1330,
                72.8295,
                false,
                false,
                0,
                480,
                false,
                null,
                null);
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private DispatchCandidateContext with(
            DispatchCandidateContext base,
            String accountStatus,
            TechnicianVerificationStatus verificationStatus,
            Boolean activeStatus,
            Boolean hasVerifiedSkill,
            Boolean coversServiceArea,
            Boolean online,
            Instant onlineUntil,
            PresenceStatus presenceStatus,
            LocationState locationState,
            Boolean locationFresh,
            Boolean hasActiveJob,
            Boolean excluded) {
        return new DispatchCandidateContext(
                base.technicianId(),
                base.displayName(),
                base.phoneE164(),
                base.preferredLanguage(),
                accountStatus != null ? accountStatus : base.accountStatus(),
                verificationStatus != null ? verificationStatus : base.verificationStatus(),
                activeStatus != null ? activeStatus : base.activeStatus(),
                hasVerifiedSkill != null ? hasVerifiedSkill : base.hasVerifiedSkill(),
                coversServiceArea != null ? coversServiceArea : base.coversServiceArea(),
                online != null ? online : base.online(),
                onlineUntil != null ? onlineUntil : base.onlineUntil(),
                presenceStatus != null ? presenceStatus : base.presenceStatus(),
                locationState != null ? locationState : base.locationState(),
                locationFresh != null ? locationFresh : base.locationFresh(),
                base.freshPostGisDistanceMeters(),
                base.baseLatitude(),
                base.baseLongitude(),
                hasActiveJob != null ? hasActiveJob : base.hasActiveAssignedJob(),
                excluded != null ? excluded : base.previouslyExcludedForRequest(),
                base.recentCancellations7d(),
                base.ratingAvgX100(),
                base.reliabilityReviewRequired(),
                base.lastOfferedAt(),
                base.lastAssignedAt());
    }
}
