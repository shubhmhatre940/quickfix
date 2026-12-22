package com.quickfix.technician.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TechnicianDispatchLookupService {

    List<TechnicianDispatchProfileDto> findCandidateProfilesForServiceAndArea(
            UUID serviceId, UUID serviceAreaId, Instant now);

    Optional<TechnicianTrackingSummaryDto> findTechnicianSummary(UUID technicianId);

    void recordOfferSent(UUID technicianId, Instant now);

    void recordAssignmentWon(UUID technicianId, Instant now);

    TechnicianCancellationResultDto recordPostAcceptanceCancellation(
            UUID technicianId, UUID serviceRequestId, String reason, Instant now);

    void setBaseLocation(UUID technicianId, double latitude, double longitude);

    void provisionApprovedPilotTechnician(
            UUID technicianId,
            List<UUID> serviceIds,
            UUID serviceAreaId,
            String preferredLanguage,
            String agreementVersion,
            double baseLatitude,
            double baseLongitude,
            Instant now);
}
