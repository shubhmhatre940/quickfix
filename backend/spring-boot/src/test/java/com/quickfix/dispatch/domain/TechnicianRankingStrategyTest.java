package com.quickfix.dispatch.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.technician.api.TechnicianVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TechnicianRankingStrategyTest {

    private static final Instant NOW = Instant.parse("2026-12-22T06:00:00Z");
    private static final double REQ_LAT = 19.1330;
    private static final double REQ_LNG = 72.8295;

    private final TechnicianRankingStrategy strategy = new DefaultTechnicianRankingStrategy();

    @Test
    void ranksFreshPostGisCandidatesByDistanceBandThenReliabilityAndFairRotation() {
        UUID closerId = UUID.randomUUID();
        UUID comparableFairerId = UUID.randomUUID();
        UUID comparableRecentOfferId = UUID.randomUUID();
        UUID comparableFlaggedId = UUID.randomUUID();
        UUID outsideWaveId = UUID.randomUUID();

        DispatchCandidateContext closer =
                candidate(closerId, true, LocationState.LIVE, 200, null, null, 0, 480, false, NOW.minusSeconds(60));
        DispatchCandidateContext comparableFairer = candidate(
                comparableFairerId, true, LocationState.LIVE, 620, null, null, 0, 490, false, NOW.minusSeconds(3600));
        DispatchCandidateContext comparableRecent = candidate(
                comparableRecentOfferId,
                true,
                LocationState.LIVE,
                580,
                null,
                null,
                0,
                490,
                false,
                NOW.minusSeconds(10));
        DispatchCandidateContext comparableFlagged = candidate(
                comparableFlaggedId, true, LocationState.LIVE, 550, null, null, 3, 490, true, NOW.minusSeconds(7200));
        DispatchCandidateContext outsideWave =
                candidate(outsideWaveId, true, LocationState.LIVE, 1500, null, null, 0, 500, false, null);

        List<RankedDispatchCandidate> ranked = strategy.rankForWave(
                List.of(comparableFlagged, comparableRecent, outsideWave, comparableFairer, closer),
                REQ_LAT,
                REQ_LNG,
                0,
                1,
                false);

        assertThat(ranked)
                .extracting(r -> r.candidate().technicianId())
                .containsExactly(closerId, comparableFairerId, comparableRecentOfferId, comparableFlaggedId);
        assertThat(ranked).allSatisfy(r -> {
            assertThat(r.usedLiveGps()).isTrue();
            assertThat(r.usedBaseFallback()).isFalse();
        });
    }

    @Test
    void neverTreatsStaleOrMissingGpsAsLiveAndUsesBaseLocationOnlyAsLowConfidenceTieBreakerWhenAllowed() {
        UUID freshId = UUID.randomUUID();
        UUID staleNearBaseId = UUID.randomUUID();
        UUID missingFarBaseId = UUID.randomUUID();

        DispatchCandidateContext fresh =
                candidate(freshId, true, LocationState.LIVE, 800, 19.1400, 72.8350, 0, 480, false, null);
        DispatchCandidateContext staleNearBase =
                candidate(staleNearBaseId, false, LocationState.STALE, null, 19.1332, 72.8296, 0, 500, false, null);
        DispatchCandidateContext missingFarBase = candidate(
                missingFarBaseId, false, LocationState.GPS_UNAVAILABLE, null, 19.1380, 72.8320, 0, 500, false, null);

        // When allowOffersWithoutFreshGps=false -> stale/missing candidates MUST be excluded
        List<RankedDispatchCandidate> strict =
                strategy.rankForWave(List.of(staleNearBase, missingFarBase, fresh), REQ_LAT, REQ_LNG, 0, 1, false);
        assertThat(strict).extracting(r -> r.candidate().technicianId()).containsExactly(freshId);

        // When allowOffersWithoutFreshGps=true -> fresh GPS ALWAYS beats stale/missing, and base location is never
        // marked live
        List<RankedDispatchCandidate> permissive =
                strategy.rankForWave(List.of(missingFarBase, staleNearBase, fresh), REQ_LAT, REQ_LNG, 0, 1, true);
        assertThat(permissive)
                .extracting(r -> r.candidate().technicianId())
                .containsExactly(freshId, staleNearBaseId, missingFarBaseId);
        assertThat(permissive.get(0).usedLiveGps()).isTrue();
        assertThat(permissive.get(1).usedLiveGps()).isFalse();
        assertThat(permissive.get(1).usedBaseFallback()).isTrue();
        assertThat(permissive.get(2).usedLiveGps()).isFalse();
        assertThat(permissive.get(2).usedBaseFallback()).isTrue();
    }

    @SuppressWarnings("checkstyle:ParameterNumber")
    private DispatchCandidateContext candidate(
            UUID id,
            boolean fresh,
            LocationState locState,
            Integer postGisDist,
            Double baseLat,
            Double baseLng,
            long recentCancels,
            int ratingX100,
            boolean reviewFlag,
            Instant lastOffered) {
        return new DispatchCandidateContext(
                id,
                "Tech " + id.toString().substring(0, 4),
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
                locState,
                fresh,
                postGisDist,
                baseLat,
                baseLng,
                false,
                false,
                recentCancels,
                ratingX100,
                reviewFlag,
                lastOffered,
                null);
    }
}
