package com.quickfix.tracking.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.presence.api.ActiveLocationSessionDto;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.PresenceSessionView;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.shared.events.TechnicianOnlineLocationEvent;
import com.quickfix.shared.security.LocationRateLimiter;
import com.quickfix.tracking.api.LocationIngestionResultDto;
import com.quickfix.tracking.api.LocationValidationRules;
import com.quickfix.tracking.repository.TechnicianLocationSnapshotRepository;
import com.quickfix.tracking.web.dto.LocationIssueRequest;
import com.quickfix.tracking.web.dto.LocationUpdateRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocationIngestionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(LocationIngestionService.class);

    private final PresenceStateService presenceStateService;
    private final OperationalPolicyLookupService policyLookupService;
    private final TechnicianLocationSnapshotRepository snapshotRepository;
    private final LocationRateLimiter locationRateLimiter;
    private final AuditService auditService;
    private final Clock clock;

    public LocationIngestionService(
            PresenceStateService presenceStateService,
            OperationalPolicyLookupService policyLookupService,
            TechnicianLocationSnapshotRepository snapshotRepository,
            LocationRateLimiter locationRateLimiter,
            AuditService auditService,
            Clock clock) {
        this.presenceStateService = presenceStateService;
        this.policyLookupService = policyLookupService;
        this.snapshotRepository = snapshotRepository;
        this.locationRateLimiter = locationRateLimiter;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public LocationIngestionResultDto ingestLocation(UUID technicianId, LocationUpdateRequest request) {
        locationRateLimiter.checkAllowed("TECH_LOC:" + technicianId);

        ActiveLocationSessionDto session = presenceStateService.requireActiveLocationSession(technicianId);
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);

        LocationValidationRules.validateCoordinates(request.latitude(), request.longitude());
        LocationValidationRules.validateAccuracy(request.accuracyM(), policy.maxAcceptableAccuracyMeters());
        LocationValidationRules.validateTimestamp(
                request.recordedAt(), now, policy.maxTimestampAgeSeconds(), policy.maxFutureSkewSeconds());

        LocationState nextLocationState =
                LocationValidationRules.classifyLocationState(request.accuracyM(), policy.degradedAccuracyMeters());

        String throttleReason = evaluateThrottleReason(session, request, policy);
        boolean throttled = throttleReason != null;

        PresenceSessionView updatedPresence = presenceStateService.recordAcceptedLocation(
                technicianId,
                session.sessionId(),
                request.latitude(),
                request.longitude(),
                request.accuracyM(),
                request.source().trim(),
                request.recordedAt(),
                nextLocationState,
                !throttled);

        if (!throttled) {
            snapshotRepository.insertSnapshot(
                    UUID.randomUUID(),
                    technicianId,
                    session.sessionId(),
                    request.longitude(),
                    request.latitude(),
                    request.accuracyM(),
                    request.source().trim(),
                    session.locationMode().name(),
                    request.requestContextId(),
                    request.recordedAt(),
                    now);
        }

        return new LocationIngestionResultDto(
                true,
                !throttled,
                throttled,
                throttleReason,
                updatedPresence.locationState(),
                updatedPresence.status(),
                request.recordedAt(),
                now,
                request.accuracyM());
    }

    @Transactional
    public PresenceSessionView reportLocationIssue(UUID technicianId, LocationIssueRequest request) {
        return presenceStateService.recordLocationIssue(technicianId, request.locationState(), request.detail());
    }

    @EventListener
    @Transactional
    public void onOnlineLocationCaptured(TechnicianOnlineLocationEvent event) {
        snapshotRepository.insertSnapshot(
                UUID.randomUUID(),
                event.technicianId(),
                event.sessionId(),
                event.longitude(),
                event.latitude(),
                event.accuracyM(),
                event.source(),
                event.locationMode(),
                null,
                event.recordedAt(),
                Instant.now(clock));
    }

    /**
     * Deletes raw location snapshots older than the configured retention period.
     * Invoked periodically by {@link LocationRetentionScheduler} and callable directly in tests.
     */
    @Transactional
    public int purgeExpiredRawSnapshots() {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        Instant cutoff = now.minus(Duration.ofDays(policy.rawLocationRetentionDays()));
        int deleted = snapshotRepository.deleteSnapshotsOlderThan(cutoff);
        if (deleted > 0) {
            LOGGER.info(
                    "Purged {} raw location snapshots older than {} days", deleted, policy.rawLocationRetentionDays());
            auditService.record(new AuditEventCommand(
                    null,
                    "SYSTEM",
                    "LOCATION_RETENTION_PURGE",
                    "TECHNICIAN_LOCATION_SNAPSHOTS",
                    "RETENTION_JOB",
                    null,
                    Map.of(
                            "deletedCount", deleted,
                            "retentionDays", policy.rawLocationRetentionDays(),
                            "cutoff", cutoff.toString()),
                    "Scheduled raw GPS history retention cleanup",
                    "system",
                    null));
        }
        return deleted;
    }

    private String evaluateThrottleReason(
            ActiveLocationSessionDto session, LocationUpdateRequest request, TrackingPresencePolicyView policy) {
        if (session.latestLocationAt() == null) {
            return null;
        }
        if (!request.recordedAt().isAfter(session.latestLocationAt())) {
            return "DUPLICATE_OR_OUT_OF_ORDER_TIMESTAMP";
        }
        long elapsedSeconds = Duration.between(session.latestLocationAt(), request.recordedAt())
                .getSeconds();
        if (elapsedSeconds < policy.minUpdateIntervalSeconds()) {
            return "MIN_INTERVAL_THROTTLED";
        }
        if (session.latestLatitude() != null && session.latestLongitude() != null) {
            double distanceMeters = LocationValidationRules.haversineDistanceMeters(
                    session.latestLatitude(), session.latestLongitude(), request.latitude(), request.longitude());
            long heartbeatWindowSeconds =
                    Math.max(policy.minUpdateIntervalSeconds(), policy.staleThresholdSeconds() / 2L);
            if (distanceMeters < policy.minMovementMeters() && elapsedSeconds < heartbeatWindowSeconds) {
                return "TINY_MOVEMENT_THROTTLED";
            }
        }
        return null;
    }
}
