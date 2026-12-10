package com.quickfix.tracking.api;

import com.quickfix.presence.api.LocationState;
import com.quickfix.shared.error.ApiException;
import java.time.Instant;
import org.springframework.http.HttpStatus;

/**
 * Pure validation and Haversine distance calculations for technician GPS ingestion.
 */
public final class LocationValidationRules {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private LocationValidationRules() {}

    public static void validateCoordinates(double latitude, double longitude) {
        if (Double.isNaN(latitude)
                || Double.isInfinite(latitude)
                || Double.isNaN(longitude)
                || Double.isInfinite(longitude)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "Latitude and longitude must be finite numbers");
        }
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "Coordinates out of geographic range");
        }
        if (Math.abs(latitude) < 0.0001 && Math.abs(longitude) < 0.0001) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_COORDINATES", "Null-island (0,0) coordinates are rejected");
        }
    }

    public static void validateAccuracy(float accuracyM, int maxAcceptableAccuracyMeters) {
        if (Float.isNaN(accuracyM) || Float.isInfinite(accuracyM) || accuracyM <= 0.0f) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LOCATION_ACCURACY",
                    "GPS accuracy must be a positive number in meters");
        }
        if (accuracyM > maxAcceptableAccuracyMeters) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "LOCATION_ACCURACY_TOO_POOR",
                    "GPS accuracy exceeds maximum allowed threshold of " + maxAcceptableAccuracyMeters + " meters");
        }
    }

    public static void validateTimestamp(Instant recordedAt, Instant now, int maxAgeSeconds, int maxFutureSkewSeconds) {
        if (recordedAt == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LOCATION_TIMESTAMP", "Timestamp is required");
        }
        if (recordedAt.isBefore(now.minusSeconds(maxAgeSeconds))) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "LOCATION_TIMESTAMP_TOO_OLD",
                    "GPS timestamp is older than the allowed window of " + maxAgeSeconds + " seconds");
        }
        if (recordedAt.isAfter(now.plusSeconds(maxFutureSkewSeconds))) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "LOCATION_TIMESTAMP_IN_FUTURE", "GPS timestamp is too far in the future");
        }
    }

    public static LocationState classifyLocationState(float accuracyM, int degradedAccuracyMeters) {
        return accuracyM > degradedAccuracyMeters ? LocationState.DEGRADED : LocationState.LIVE;
    }

    public static double haversineDistanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double sinLat = Math.sin(dLat / 2.0);
        double sinLng = Math.sin(dLng / 2.0);
        double a = sinLat * sinLat + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * sinLng * sinLng;
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_METERS * c;
    }
}
