package com.quickfix.presence.api;

import java.time.Instant;
import java.util.UUID;

public record PostGisCandidateDistanceDto(
        UUID technicianId,
        double latitude,
        double longitude,
        Float accuracyM,
        Instant locationAt,
        int distanceMeters,
        LocationState locationState) {}
