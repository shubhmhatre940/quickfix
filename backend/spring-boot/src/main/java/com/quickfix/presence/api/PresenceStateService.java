package com.quickfix.presence.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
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

    void markTechnicianBusy(UUID technicianId, UUID requestId);

    void releaseTechnicianFromJob(UUID technicianId);

    void setJobLocationMode(UUID technicianId, LocationMode mode);

    List<OnlineTechnicianPresenceDto> listTechniciansWithCoordinates();

    Optional<OnlineTechnicianPresenceDto> getTechnicianLiveSnapshot(UUID technicianId);

    /**
     * Queries online AVAILABLE technicians with fresh live GPS inside the PostGIS geography distance
     * band {@code [minMeters, maxMeters]} using {@code ST_DWithin} / {@code ST_Distance} and the
     * {@code technician_presence_location_gix} GIST index.
     */
    List<PostGisCandidateDistanceDto> findFreshPostGisCandidates(
            double latitude, double longitude, double minMeters, double maxMeters, Instant freshAfter, Instant now);

    void goOnlineForLocalSeed(UUID technicianId, double latitude, double longitude, float accuracyM, Instant now);
}
