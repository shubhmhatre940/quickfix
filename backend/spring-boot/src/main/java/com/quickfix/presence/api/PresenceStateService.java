package com.quickfix.presence.api;

import java.time.Instant;
import java.util.UUID;

public interface PresenceStateService {

    ActiveLocationSessionDto requireActiveLocationSession(UUID technicianId);

    PresenceSessionView recordAcceptedLocation(
            UUID technicianId,
            UUID sessionId,
            double latitude,
            double longitude,
            float accuracyM,
            String source,
            Instant recordedAt,
            LocationState locationState,
            boolean positionChanged);

    PresenceSessionView recordLocationIssue(UUID technicianId, LocationState issueState, String detail);
}
