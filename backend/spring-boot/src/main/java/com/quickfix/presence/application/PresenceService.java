package com.quickfix.presence.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.presence.api.ActiveLocationSessionDto;
import com.quickfix.presence.api.LocationMode;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.OnlineTechnicianPresenceDto;
import com.quickfix.presence.api.PostGisCandidateDistanceDto;
import com.quickfix.presence.api.PresenceSessionView;
import com.quickfix.presence.api.PresenceStateMachine;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.presence.domain.TechnicianPresenceEntity;
import com.quickfix.presence.repository.TechnicianPresenceRepository;
import com.quickfix.presence.web.dto.AdminTechnicianPresenceView;
import com.quickfix.presence.web.dto.GoOnlineRequest;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.events.BookingCancelledEvent;
import com.quickfix.shared.events.TechnicianLocationUpdatedEvent;
import com.quickfix.shared.events.TechnicianOnlineLocationEvent;
import com.quickfix.shared.events.TechnicianStatusChangedEvent;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.TechnicianEligibilityDto;
import com.quickfix.technician.api.TechnicianEligibilityService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PresenceService implements PresenceStateService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PresenceService.class);

    private final TechnicianPresenceRepository presenceRepository;
    private final TechnicianEligibilityService eligibilityService;
    private final OperationalPolicyLookupService policyLookupService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public PresenceService(
            TechnicianPresenceRepository presenceRepository,
            TechnicianEligibilityService eligibilityService,
            OperationalPolicyLookupService policyLookupService,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.presenceRepository = presenceRepository;
        this.eligibilityService = eligibilityService;
        this.policyLookupService = policyLookupService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PresenceSessionView getPresence(UUID technicianId) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity entity = presenceRepository
                .findById(technicianId)
                .orElseGet(() -> new TechnicianPresenceEntity(technicianId, now));
        return toView(entity, policy, now);
    }

    @Transactional
    public PresenceSessionView goOnline(
            UUID technicianId, GoOnlineRequest request, AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianEligibilityDto eligibility = eligibilityService.getEligibility(technicianId);
        if (!eligibility.canGoOnline()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "TECHNICIAN_NOT_ELIGIBLE_ONLINE",
                    "Cannot go online: " + String.join("; ", eligibility.blockingReasons()));
        }

        validateInitialFix(request, policy, now);

        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        PresenceStateMachine.assertCanTransition(presence.getStatus(), PresenceStatus.AVAILABLE);

        LocationState initialLocationState =
                request.accuracyM() > policy.degradedAccuracyMeters() ? LocationState.DEGRADED : LocationState.LIVE;
        UUID newSessionId = UUID.randomUUID();
        Instant onlineUntil = now.plus(Duration.ofMinutes(policy.onlineSessionDurationMinutes()));
        String source = request.source().trim();

        presence.goOnline(
                newSessionId,
                initialLocationState,
                request.accuracyM(),
                source,
                request.recordedAt(),
                onlineUntil,
                now);
        presenceRepository.save(presence);
        presenceRepository.updateLatestLocation(technicianId, request.longitude(), request.latitude());

        eventPublisher.publishEvent(new TechnicianOnlineLocationEvent(
                technicianId,
                newSessionId,
                request.latitude(),
                request.longitude(),
                request.accuracyM(),
                source,
                LocationMode.WAITING.name(),
                request.recordedAt()));
        publishLocationUpdate(
                presence, request.latitude(), request.longitude(), request.accuracyM(), request.recordedAt(), now);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_WENT_ONLINE",
                "TECHNICIAN_PRESENCE",
                technicianId.toString(),
                null,
                Map.of(
                        "status", PresenceStatus.AVAILABLE.name(),
                        "locationState", initialLocationState.name(),
                        "onlineUntil", onlineUntil.toString()),
                "Technician started online availability session with consent-based GPS",
                sourceIp,
                principal.sessionId()));

        return toView(presence, policy, now);
    }

    @Transactional
    public PresenceSessionView renewSession(UUID technicianId, AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = presenceRepository
                .findById(technicianId)
                .orElseThrow(() ->
                        new ApiException(HttpStatus.CONFLICT, "SESSION_OFFLINE", "Technician is currently OFFLINE"));
        if (!presence.isOnline()
                || presence.getStatus() == PresenceStatus.OFFLINE
                || presence.getStatus() == PresenceStatus.SUSPENDED) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "SESSION_OFFLINE", "Cannot renew session while " + presence.getStatus());
        }
        if (presence.getOnlineUntil() != null && !presence.getOnlineUntil().isAfter(now)) {
            presence.goOffline(now);
            presenceRepository.save(presence);
            throw new ApiException(
                    HttpStatus.CONFLICT, "SESSION_EXPIRED", "Online session has expired; please go online again");
        }

        Instant newExpiry = now.plus(Duration.ofMinutes(policy.onlineSessionDurationMinutes()));
        presence.renewSession(newExpiry, now);
        presenceRepository.save(presence);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_SESSION_RENEWED",
                "TECHNICIAN_PRESENCE",
                technicianId.toString(),
                null,
                Map.of("onlineUntil", newExpiry.toString()),
                "Technician renewed active online presence session",
                sourceIp,
                principal.sessionId()));

        return toView(presence, policy, now);
    }

    @Transactional
    public PresenceSessionView pause(UUID technicianId, AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        PresenceStateMachine.assertCanTransition(presence.getStatus(), PresenceStatus.PAUSED);

        presence.transitionStatus(PresenceStatus.PAUSED, now);
        presenceRepository.save(presence);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_PRESENCE_PAUSED",
                "TECHNICIAN_PRESENCE",
                technicianId.toString(),
                null,
                Map.of("status", PresenceStatus.PAUSED.name()),
                "Technician paused availability",
                sourceIp,
                principal.sessionId()));
        return toView(presence, policy, now);
    }

    @Transactional
    public PresenceSessionView resume(UUID technicianId, AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        if (!presence.isOnline() || !presence.isLocationSharingEnabled()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "SESSION_OFFLINE",
                    "Technician must go online with a fresh GPS fix before becoming AVAILABLE");
        }
        PresenceStateMachine.assertCanTransition(presence.getStatus(), PresenceStatus.AVAILABLE);
        presence.transitionStatus(PresenceStatus.AVAILABLE, now);
        presenceRepository.save(presence);

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_PRESENCE_RESUMED",
                "TECHNICIAN_PRESENCE",
                technicianId.toString(),
                null,
                Map.of("status", PresenceStatus.AVAILABLE.name()),
                "Technician resumed AVAILABLE status",
                sourceIp,
                principal.sessionId()));
        return toView(presence, policy, now);
    }

    @Transactional
    public PresenceSessionView goOffline(UUID technicianId, AuthenticatedPrincipal principal, String sourceIp) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        PresenceStatus previous = presence.getStatus();
        if (previous != PresenceStatus.SUSPENDED) {
            PresenceStateMachine.assertCanTransition(previous, PresenceStatus.OFFLINE);
            presence.goOffline(now);
            presenceRepository.save(presence);
            publishLocationUpdate(presence, null, null, null, null, now);
        }

        auditService.record(new AuditEventCommand(
                principal.userId(),
                principal.role().name(),
                "TECHNICIAN_WENT_OFFLINE",
                "TECHNICIAN_PRESENCE",
                technicianId.toString(),
                Map.of("status", previous.name()),
                Map.of(
                        "status",
                        presence.getStatus().name(),
                        "locationState",
                        presence.getLocationState().name()),
                "Technician went offline and stopped location sharing",
                sourceIp,
                principal.sessionId()));

        return toView(presence, policy, now);
    }

    @Transactional
    public PresenceSessionView updateLocationMode(UUID technicianId, LocationMode locationMode) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        if (!presence.isOnline()) {
            throw new ApiException(HttpStatus.CONFLICT, "SESSION_OFFLINE", "Cannot change location mode while offline");
        }
        presence.updateLocationMode(locationMode, now);
        presenceRepository.save(presence);
        return toView(presence, policy, now);
    }

    @Override
    @Transactional
    public ActiveLocationSessionDto requireActiveLocationSession(UUID technicianId) {
        Instant now = Instant.now(clock);
        TechnicianPresenceEntity presence = presenceRepository
                .findById(technicianId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "SESSION_OFFLINE",
                        "Technician is OFFLINE; location updates are rejected"));
        if (!presence.isOnline()
                || presence.getStatus() == PresenceStatus.OFFLINE
                || presence.getStatus() == PresenceStatus.SUSPENDED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "SESSION_OFFLINE",
                    "Location update rejected because presence status is " + presence.getStatus());
        }
        if (!presence.isLocationSharingEnabled() || presence.getSessionId() == null) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "LOCATION_SHARING_DISABLED",
                    "Location sharing is not enabled for the current session");
        }
        if (presence.getOnlineUntil() != null && !presence.getOnlineUntil().isAfter(now)) {
            presence.goOffline(now);
            presenceRepository.save(presence);
            throw new ApiException(
                    HttpStatus.CONFLICT, "SESSION_EXPIRED", "Online session has expired; renew or go online again");
        }

        Optional<TechnicianPresenceRepository.LatestCoordinateProjection> coord =
                presenceRepository.findLatestCoordinate(technicianId);
        return new ActiveLocationSessionDto(
                technicianId,
                presence.getSessionId(),
                presence.getStatus(),
                presence.getLocationMode(),
                presence.isLocationSharingEnabled(),
                presence.getOnlineUntil(),
                coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLatitude)
                        .orElse(null),
                coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLongitude)
                        .orElse(null),
                presence.getLatestLocationAt(),
                presence.getLastSeenAt());
    }

    @Override
    @Transactional
    public PresenceSessionView recordAcceptedLocation(
            UUID technicianId,
            UUID sessionId,
            double latitude,
            double longitude,
            float accuracyM,
            String source,
            Instant recordedAt,
            LocationState locationState,
            boolean positionChanged) {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = presenceRepository
                .findById(technicianId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.CONFLICT, "SESSION_OFFLINE", "Presence session missing"));
        if (!presence.isOnline() || !sessionId.equals(presence.getSessionId())) {
            throw new ApiException(HttpStatus.CONFLICT, "SESSION_OFFLINE", "Session is no longer active");
        }

        if (positionChanged) {
            presence.recordFreshLocation(accuracyM, source, recordedAt, locationState, now);
            presenceRepository.save(presence);
            presenceRepository.updateLatestLocation(technicianId, longitude, latitude);
            publishLocationUpdate(presence, latitude, longitude, accuracyM, recordedAt, now);
        } else {
            presence.recordHeartbeatOnly(now);
            presenceRepository.save(presence);
        }
        return toView(presence, policy, now);
    }

    @Override
    @Transactional
    public PresenceSessionView recordLocationIssue(UUID technicianId, LocationState issueState, String detail) {
        if (issueState != LocationState.PERMISSION_DENIED && issueState != LocationState.GPS_UNAVAILABLE) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "VALIDATION_FAILED",
                    "Issue state must be PERMISSION_DENIED or GPS_UNAVAILABLE");
        }
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        presence.markLocationIssue(issueState, now);
        presenceRepository.save(presence);
        publishLocationUpdate(presence, null, null, presence.getLatestAccuracyM(), presence.getLatestLocationAt(), now);
        return toView(presence, policy, now);
    }

    @Override
    @Transactional
    public void markTechnicianBusy(UUID technicianId, UUID requestId) {
        Instant now = Instant.now(clock);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, now);
        if (presence.getStatus() != PresenceStatus.BUSY) {
            presence.transitionStatus(PresenceStatus.BUSY, now);
        }
        if (presence.isOnline()) {
            presence.updateLocationMode(LocationMode.EN_ROUTE, now);
        }
        presenceRepository.save(presence);
        Optional<TechnicianPresenceRepository.LatestCoordinateProjection> coord =
                presenceRepository.findLatestCoordinate(technicianId);
        publishLocationUpdate(
                presence,
                coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLatitude)
                        .orElse(null),
                coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLongitude)
                        .orElse(null),
                presence.getLatestAccuracyM(),
                presence.getLatestLocationAt(),
                now);
    }

    @Override
    @Transactional
    public void releaseTechnicianFromJob(UUID technicianId) {
        if (technicianId == null) {
            return;
        }
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        presenceRepository.findById(technicianId).ifPresent(presence -> {
            if (!presence.isOnline()
                    || (presence.getOnlineUntil() != null
                            && !presence.getOnlineUntil().isAfter(now))) {
                presence.goOffline(now);
            } else {
                presence.updateLocationMode(LocationMode.WAITING, now);
                if (isLocationStale(presence, policy, now)) {
                    presence.markStale(now);
                } else if (presence.getStatus() == PresenceStatus.BUSY) {
                    presence.transitionStatus(PresenceStatus.AVAILABLE, now);
                }
            }
            presenceRepository.save(presence);
            Optional<TechnicianPresenceRepository.LatestCoordinateProjection> coord =
                    presenceRepository.findLatestCoordinate(technicianId);
            publishLocationUpdate(
                    presence,
                    coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLatitude)
                            .orElse(null),
                    coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLongitude)
                            .orElse(null),
                    presence.getLatestAccuracyM(),
                    presence.getLatestLocationAt(),
                    now);
        });
    }

    @Override
    @Transactional
    public void setJobLocationMode(UUID technicianId, LocationMode mode) {
        if (technicianId == null || mode == null) {
            return;
        }
        Instant now = Instant.now(clock);
        presenceRepository.findById(technicianId).ifPresent(presence -> {
            if (presence.isOnline()) {
                presence.updateLocationMode(mode, now);
                presenceRepository.save(presence);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<OnlineTechnicianPresenceDto> listTechniciansWithCoordinates() {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        Map<UUID, TechnicianPresenceRepository.TechnicianCoordinateProjection> coords = new HashMap<>();
        for (TechnicianPresenceRepository.TechnicianCoordinateProjection c :
                presenceRepository.findAllLatestCoordinates()) {
            coords.put(c.getTechnicianId(), c);
        }
        return presenceRepository.findAll().stream()
                .map(entity -> toOnlineDto(entity, coords.get(entity.getTechnicianId()), policy, now))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OnlineTechnicianPresenceDto> getTechnicianLiveSnapshot(UUID technicianId) {
        if (technicianId == null) {
            return Optional.empty();
        }
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        return presenceRepository.findById(technicianId).map(entity -> {
            Optional<TechnicianPresenceRepository.LatestCoordinateProjection> coord =
                    presenceRepository.findLatestCoordinate(technicianId);
            PresenceSessionView view = toView(entity, policy, now);
            boolean stale = view.locationState() == LocationState.STALE
                    || view.status() == PresenceStatus.LOCATION_STALE
                    || !view.online();
            return new OnlineTechnicianPresenceDto(
                    view.technicianId(),
                    view.online(),
                    view.status(),
                    view.locationState(),
                    view.locationMode(),
                    view.onlineUntil(),
                    coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLatitude)
                            .orElse(null),
                    coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLongitude)
                            .orElse(null),
                    view.latestAccuracyM(),
                    view.latestLocationAt(),
                    view.lastSeenAt(),
                    stale);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<PostGisCandidateDistanceDto> findFreshPostGisCandidates(
            double latitude, double longitude, double minMeters, double maxMeters, Instant freshAfter, Instant now) {
        return presenceRepository
                .findFreshCandidatesWithinBand(latitude, longitude, minMeters, maxMeters, freshAfter, now)
                .stream()
                .map(p -> new PostGisCandidateDistanceDto(
                        p.getTechnicianId(),
                        p.getLatitude(),
                        p.getLongitude(),
                        p.getAccuracyM(),
                        p.getLocationAt(),
                        p.getDistanceMeters() != null ? p.getDistanceMeters() : 0,
                        LocationState.valueOf(p.getLocationState())))
                .toList();
    }

    @Override
    @Transactional
    public void goOnlineForLocalSeed(
            UUID technicianId, double latitude, double longitude, float accuracyM, Instant now) {
        Instant evalNow = now != null ? now : Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(evalNow);
        TechnicianPresenceEntity presence = getOrCreatePresence(technicianId, evalNow);
        LocationState locState =
                accuracyM > policy.degradedAccuracyMeters() ? LocationState.DEGRADED : LocationState.LIVE;
        UUID sessionId = UUID.randomUUID();
        Instant onlineUntil = evalNow.plus(Duration.ofMinutes(policy.onlineSessionDurationMinutes()));
        presence.goOnline(sessionId, locState, accuracyM, "LOCAL_DEV_SEED", evalNow, onlineUntil, evalNow);
        presenceRepository.saveAndFlush(presence);
        presenceRepository.updateLatestLocation(technicianId, longitude, latitude);
        eventPublisher.publishEvent(new TechnicianOnlineLocationEvent(
                technicianId, sessionId, latitude, longitude, accuracyM, "LOCAL_DEV_SEED", "WAITING", evalNow));
        publishLocationUpdate(presence, latitude, longitude, accuracyM, evalNow, evalNow);
    }

    @EventListener
    @Transactional
    public void onBookingCancelled(BookingCancelledEvent event) {
        if (event.previouslyAssignedTechnicianId() != null) {
            releaseTechnicianFromJob(event.previouslyAssignedTechnicianId());
        }
    }

    @EventListener
    @Transactional
    public void onTechnicianStatusChanged(TechnicianStatusChangedEvent event) {
        Instant now = Instant.now(clock);
        presenceRepository.findById(event.technicianId()).ifPresent(presence -> {
            if ("SUSPENDED".equals(event.verificationStatus())) {
                presence.suspend(now);
                presenceRepository.save(presence);
            } else if (!"APPROVED".equals(event.verificationStatus()) || !event.activeStatus()) {
                if (presence.isOnline()) {
                    presence.goOffline(now);
                    presenceRepository.save(presence);
                }
            } else if (presence.getStatus() == PresenceStatus.SUSPENDED) {
                PresenceStateMachine.assertCanTransition(PresenceStatus.SUSPENDED, PresenceStatus.OFFLINE);
                presence.goOffline(now);
                presenceRepository.save(presence);
            }
        });
    }

    /**
     * Marks expired online sessions OFFLINE/STOPPED and stale online technicians LOCATION_STALE/STALE.
     * Invoked periodically by {@link PresenceMaintenanceScheduler} and callable directly in tests.
     */
    @Transactional
    public MaintenanceSweepResult runMaintenanceSweep() {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        List<TechnicianPresenceEntity> onlineTechs = presenceRepository.findByOnlineTrue();
        int expiredCount = 0;
        int staleMarkedCount = 0;

        for (TechnicianPresenceEntity presence : onlineTechs) {
            if (presence.getOnlineUntil() != null && !presence.getOnlineUntil().isAfter(now)) {
                presence.goOffline(now);
                presenceRepository.save(presence);
                expiredCount++;
                auditService.record(new AuditEventCommand(
                        null,
                        "SYSTEM",
                        "TECHNICIAN_SESSION_EXPIRED",
                        "TECHNICIAN_PRESENCE",
                        presence.getTechnicianId().toString(),
                        null,
                        Map.of("status", PresenceStatus.OFFLINE.name(), "locationState", LocationState.STOPPED.name()),
                        "Online presence session expired past configured duration",
                        "system",
                        null));
                continue;
            }

            if (isLocationStale(presence, policy, now) && presence.getLocationState() != LocationState.STALE) {
                presence.markStale(now);
                presenceRepository.save(presence);
                staleMarkedCount++;
                Optional<TechnicianPresenceRepository.LatestCoordinateProjection> coord =
                        presenceRepository.findLatestCoordinate(presence.getTechnicianId());
                publishLocationUpdate(
                        presence,
                        coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLatitude)
                                .orElse(null),
                        coord.map(TechnicianPresenceRepository.LatestCoordinateProjection::getLongitude)
                                .orElse(null),
                        presence.getLatestAccuracyM(),
                        presence.getLatestLocationAt(),
                        now);
            }
        }

        if (expiredCount > 0 || staleMarkedCount > 0) {
            LOGGER.info(
                    "Presence maintenance sweep completed: expiredSessions={}, markedStale={}",
                    expiredCount,
                    staleMarkedCount);
        }
        return new MaintenanceSweepResult(expiredCount, staleMarkedCount);
    }

    @Transactional(readOnly = true)
    public List<AdminTechnicianPresenceView> listPresenceForAdmin() {
        Instant now = Instant.now(clock);
        TrackingPresencePolicyView policy = policyLookupService.resolveTrackingPresencePolicy(now);
        return presenceRepository.findAll().stream()
                .map(entity -> {
                    PresenceSessionView view = toView(entity, policy, now);
                    boolean stale = view.locationState() == LocationState.STALE
                            || view.status() == PresenceStatus.LOCATION_STALE;
                    return new AdminTechnicianPresenceView(
                            view.technicianId(),
                            view.online(),
                            view.status(),
                            view.locationState(),
                            view.locationSharingEnabled(),
                            view.locationMode(),
                            view.onlineSince(),
                            view.onlineUntil(),
                            view.lastSeenAt(),
                            view.latestAccuracyM(),
                            view.latestLocationAt(),
                            stale);
                })
                .toList();
    }

    private TechnicianPresenceEntity getOrCreatePresence(UUID technicianId, Instant now) {
        return presenceRepository
                .findById(technicianId)
                .orElseGet(() -> presenceRepository.save(new TechnicianPresenceEntity(technicianId, now)));
    }

    private void validateInitialFix(GoOnlineRequest request, TrackingPresencePolicyView policy, Instant now) {
        double lat = request.latitude();
        double lng = request.longitude();
        if (Double.isNaN(lat)
                || Double.isInfinite(lat)
                || Double.isNaN(lng)
                || Double.isInfinite(lng)
                || lat < -90.0
                || lat > 90.0
                || lng < -180.0
                || lng > 180.0
                || (Math.abs(lat) < 0.0001 && Math.abs(lng) < 0.0001)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_COORDINATES",
                    "A valid GPS latitude and longitude are required to go online");
        }
        float accuracy = request.accuracyM();
        if (Float.isNaN(accuracy)
                || Float.isInfinite(accuracy)
                || accuracy <= 0.0f
                || accuracy > policy.maxAcceptableAccuracyMeters()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LOCATION_ACCURACY",
                    "GPS accuracy must be > 0 and <= " + policy.maxAcceptableAccuracyMeters() + " meters");
        }
        Instant recordedAt = request.recordedAt();
        if (recordedAt.isBefore(now.minusSeconds(policy.maxTimestampAgeSeconds()))
                || recordedAt.isAfter(now.plusSeconds(policy.maxFutureSkewSeconds()))) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LOCATION_TIMESTAMP",
                    "Initial GPS timestamp is too old or too far in the future");
        }
    }

    private boolean isLocationStale(TechnicianPresenceEntity entity, TrackingPresencePolicyView policy, Instant now) {
        if (!entity.isOnline()) {
            return false;
        }
        Instant referenceTime =
                entity.getLatestLocationAt() != null ? entity.getLatestLocationAt() : entity.getOnlineSince();
        if (referenceTime == null) {
            return true;
        }
        return Duration.between(referenceTime, now).getSeconds() > policy.staleThresholdSeconds();
    }

    private PresenceSessionView toView(
            TechnicianPresenceEntity entity, TrackingPresencePolicyView policy, Instant now) {
        boolean effectiveOnline = entity.isOnline();
        PresenceStatus effectiveStatus = entity.getStatus();
        LocationState effectiveLocationState = entity.getLocationState();
        boolean effectiveSharing = entity.isLocationSharingEnabled();

        if (effectiveOnline
                && entity.getOnlineUntil() != null
                && !entity.getOnlineUntil().isAfter(now)) {
            effectiveOnline = false;
            effectiveStatus = PresenceStatus.OFFLINE;
            effectiveLocationState = LocationState.STOPPED;
            effectiveSharing = false;
        } else if (effectiveOnline && isLocationStale(entity, policy, now)) {
            // Never report stale data as LIVE even before the next scheduled sweep tick
            if (effectiveStatus != PresenceStatus.BUSY) {
                effectiveStatus = PresenceStatus.LOCATION_STALE;
            }
            if (effectiveLocationState == LocationState.LIVE || effectiveLocationState == LocationState.DEGRADED) {
                effectiveLocationState = LocationState.STALE;
            }
        }

        return new PresenceSessionView(
                entity.getTechnicianId(),
                effectiveOnline,
                effectiveStatus,
                effectiveLocationState,
                effectiveSharing,
                entity.getLocationMode(),
                effectiveOnline ? entity.getSessionId() : null,
                entity.getOnlineSince(),
                effectiveOnline ? entity.getOnlineUntil() : null,
                entity.getLastSeenAt(),
                entity.getLatestAccuracyM(),
                entity.getLatestLocationSource(),
                entity.getLatestLocationAt(),
                policy.waitingIntervalSeconds(),
                policy.enRouteIntervalSeconds(),
                policy.staleThresholdSeconds(),
                policy.degradedAccuracyMeters(),
                policy.onlineSessionDurationMinutes());
    }

    private OnlineTechnicianPresenceDto toOnlineDto(
            TechnicianPresenceEntity entity,
            TechnicianPresenceRepository.TechnicianCoordinateProjection coord,
            TrackingPresencePolicyView policy,
            Instant now) {
        PresenceSessionView view = toView(entity, policy, now);
        boolean stale = view.locationState() == LocationState.STALE
                || view.status() == PresenceStatus.LOCATION_STALE
                || !view.online();
        return new OnlineTechnicianPresenceDto(
                view.technicianId(),
                view.online(),
                view.status(),
                view.locationState(),
                view.locationMode(),
                view.onlineUntil(),
                coord != null ? coord.getLatitude() : null,
                coord != null ? coord.getLongitude() : null,
                view.latestAccuracyM(),
                view.latestLocationAt(),
                view.lastSeenAt(),
                stale);
    }

    private void publishLocationUpdate(
            TechnicianPresenceEntity entity,
            Double latitude,
            Double longitude,
            Float accuracyM,
            Instant recordedAt,
            Instant now) {
        eventPublisher.publishEvent(new TechnicianLocationUpdatedEvent(
                entity.getTechnicianId(),
                entity.isOnline(),
                entity.getStatus().name(),
                entity.getLocationState().name(),
                entity.getLocationMode().name(),
                latitude,
                longitude,
                accuracyM,
                recordedAt,
                now));
    }

    public record MaintenanceSweepResult(int expiredSessions, int markedStale) {}
}
