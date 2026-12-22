package com.quickfix.dispatch.domain;

import java.util.List;

/**
 * Pluggable Section 6.2 technician ranking strategy.
 * Fresh PostGIS distance takes precedence; stale or missing GPS is never treated as live,
 * and registered base location may only act as a low-confidence tie-breaker when permitted.
 */
public interface TechnicianRankingStrategy {

    List<RankedDispatchCandidate> rankForWave(
            List<DispatchCandidateContext> eligibleCandidates,
            Double requestLatitude,
            Double requestLongitude,
            int minRadiusKm,
            int maxRadiusKm,
            boolean allowOffersWithoutFreshGps);
}
