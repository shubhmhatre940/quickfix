package com.quickfix.shared.events;

import java.time.Instant;
import java.util.UUID;

public record TechnicianOnlineLocationEvent(
        UUID technicianId,
        UUID sessionId,
        double latitude,
        double longitude,
        float accuracyM,
        String source,
        String locationMode,
        Instant recordedAt) {}
