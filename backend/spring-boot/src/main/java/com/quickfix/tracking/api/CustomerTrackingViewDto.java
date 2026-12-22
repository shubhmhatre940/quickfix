package com.quickfix.tracking.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Privacy-preserving customer live tracking payload scoped to ONE booking.
 * Never exposes other technicians, technician phone numbers, or unrelated customer PII.
 */
public record CustomerTrackingViewDto(
        UUID bookingId,
        String bookingCode,
        String serviceName,
        String bookingStatus,
        String technicianFirstName,
        CustomerTrackingLocationStatus locationStatus,
        String statusMessage,
        String statusMessageKey,
        String language,
        boolean translationNeedsReview,
        Double technicianLatitude,
        Double technicianLongitude,
        Float accuracyMeters,
        Instant lastUpdatedAt,
        Long minutesSinceUpdate,
        Double destinationLatitude,
        Double destinationLongitude,
        String localitySummary,
        boolean etaReliable,
        Integer estimatedMinutesMin,
        Integer estimatedMinutesMax,
        String websocketTopic,
        boolean testMode) {}
