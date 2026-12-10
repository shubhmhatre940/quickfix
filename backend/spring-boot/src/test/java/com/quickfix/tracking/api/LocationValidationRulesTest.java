package com.quickfix.tracking.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.presence.api.LocationState;
import com.quickfix.shared.error.ApiException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class LocationValidationRulesTest {

    @Test
    void rejectsImpossibleCoordinatesAccuracyAndStaleOrFutureTimestamps() {
        assertThatThrownBy(() -> LocationValidationRules.validateCoordinates(91.0, 72.83))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("out of geographic range");

        assertThatThrownBy(() -> LocationValidationRules.validateCoordinates(19.12, 181.0))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> LocationValidationRules.validateCoordinates(0.0, 0.0))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Null-island");

        assertThatThrownBy(() -> LocationValidationRules.validateAccuracy(0.0f, 500))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> LocationValidationRules.validateAccuracy(550.0f, 500))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LOCATION_ACCURACY_TOO_POOR"));

        Instant now = Instant.parse("2026-06-01T10:00:00Z");
        assertThatThrownBy(() -> LocationValidationRules.validateTimestamp(now.minusSeconds(121), now, 120, 15))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LOCATION_TIMESTAMP_TOO_OLD"));

        assertThatThrownBy(() -> LocationValidationRules.validateTimestamp(now.plusSeconds(16), now, 120, 15))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("LOCATION_TIMESTAMP_IN_FUTURE"));
    }

    @Test
    void classifiesLiveVsDegradedAndComputesHaversineDistance() {
        assertThat(LocationValidationRules.classifyLocationState(20.0f, 100)).isEqualTo(LocationState.LIVE);
        assertThat(LocationValidationRules.classifyLocationState(125.0f, 100)).isEqualTo(LocationState.DEGRADED);

        double meters = LocationValidationRules.haversineDistanceMeters(19.1297, 72.8330, 19.1307, 72.8330);
        assertThat(meters).isBetween(105.0, 118.0);
    }
}
