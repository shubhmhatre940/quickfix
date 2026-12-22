package com.quickfix.dispatch.domain;

import com.quickfix.presence.api.LocationState;
import com.quickfix.tracking.api.LocationValidationRules;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Default Section 6.2 & FD-18 ranking implementation:
 * 1. Fresh live GPS candidates (ranked by PostGIS distance within the current wave band).
 * 2. When {@code allowOffersWithoutFreshGps} is true (or customer has no coordinates),
 *    low-confidence registered base location acts ONLY as a tie-breaker and NEVER sets {@code usedLiveGps=true}.
 * 3. Comparable candidates (same 250 m distance band) are broken by reliability (review flag,
 *    7-day cancellations, rating) and fair rotation (oldest lastOfferedAt / lastAssignedAt first).
 */
@Component
public class DefaultTechnicianRankingStrategy implements TechnicianRankingStrategy {

    private static final int DISTANCE_TIE_BAND_METERS = 250;

    @Override
    public List<RankedDispatchCandidate> rankForWave(
            List<DispatchCandidateContext> eligibleCandidates,
            Double requestLatitude,
            Double requestLongitude,
            int minRadiusKm,
            int maxRadiusKm,
            boolean allowOffersWithoutFreshGps) {
        if (eligibleCandidates == null || eligibleCandidates.isEmpty()) {
            return List.of();
        }
        int minMeters = Math.max(0, minRadiusKm) * 1000;
        int maxMeters = Math.max(minRadiusKm, maxRadiusKm) * 1000;
        boolean hasRequestCoords = requestLatitude != null && requestLongitude != null;

        List<RankedDispatchCandidate> waveCandidates = new ArrayList<>();
        for (DispatchCandidateContext c : eligibleCandidates) {
            boolean freshGpsUsable = c.locationFresh()
                    && (c.locationState() == LocationState.LIVE || c.locationState() == LocationState.DEGRADED);

            if (hasRequestCoords && freshGpsUsable && c.freshPostGisDistanceMeters() != null) {
                int dist = c.freshPostGisDistanceMeters();
                if (dist >= minMeters && dist <= maxMeters) {
                    waveCandidates.add(new RankedDispatchCandidate(c, dist, true, false));
                }
            } else if (!hasRequestCoords && freshGpsUsable) {
                // Customer supplied manual address without lat/lng: service-area coverage applies, no distance filter
                waveCandidates.add(new RankedDispatchCandidate(c, null, true, false));
            } else if (allowOffersWithoutFreshGps) {
                // FD-18: Stale/missing GPS is NEVER treated as live; registered base location is low-confidence only
                Integer baseDist = computeBaseDistanceMeters(c, requestLatitude, requestLongitude);
                if (baseDist == null || baseDist <= maxMeters) {
                    waveCandidates.add(new RankedDispatchCandidate(c, baseDist, false, baseDist != null));
                }
            }
        }

        waveCandidates.sort(candidateComparator());
        return List.copyOf(waveCandidates);
    }

    private Integer computeBaseDistanceMeters(DispatchCandidateContext c, Double reqLat, Double reqLng) {
        if (reqLat == null || reqLng == null || c.baseLatitude() == null || c.baseLongitude() == null) {
            return null;
        }
        double meters =
                LocationValidationRules.haversineDistanceMeters(reqLat, reqLng, c.baseLatitude(), c.baseLongitude());
        return (int) Math.round(meters);
    }

    private Comparator<RankedDispatchCandidate> candidateComparator() {
        return Comparator.comparing((RankedDispatchCandidate r) -> !r.usedLiveGps())
                .thenComparingInt(this::distanceBandBucket)
                .thenComparing((RankedDispatchCandidate r) -> r.candidate().reliabilityReviewRequired())
                .thenComparingLong((RankedDispatchCandidate r) -> r.candidate().recentCancellations7d())
                .thenComparing(Comparator.comparingInt(
                                (RankedDispatchCandidate r) -> r.candidate().ratingAvgX100())
                        .reversed())
                .thenComparing(
                        (RankedDispatchCandidate r) -> r.candidate().lastOfferedAt(),
                        Comparator.nullsFirst(Instant::compareTo))
                .thenComparing(
                        (RankedDispatchCandidate r) -> r.candidate().lastAssignedAt(),
                        Comparator.nullsFirst(Instant::compareTo))
                .thenComparingInt(r -> r.distanceMeters() != null ? r.distanceMeters() : Integer.MAX_VALUE)
                .thenComparing(r -> r.candidate().technicianId());
    }

    private int distanceBandBucket(RankedDispatchCandidate r) {
        if (r.distanceMeters() == null) {
            return Integer.MAX_VALUE;
        }
        return r.distanceMeters() / DISTANCE_TIE_BAND_METERS;
    }
}
