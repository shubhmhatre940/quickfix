package com.quickfix.dispatch.domain;

import java.time.Instant;

/**
 * Pluggable Section 6.1 technician eligibility evaluator.
 */
public interface TechnicianEligibilityEvaluator {

    EligibilityDecision evaluate(DispatchCandidateContext candidate, boolean allowOffersWithoutFreshGps, Instant now);
}
