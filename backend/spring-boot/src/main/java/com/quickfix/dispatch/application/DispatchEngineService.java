package com.quickfix.dispatch.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.booking.api.BookingDispatchView;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.configpolicy.api.DispatchPolicyView;
import com.quickfix.configpolicy.api.DispatchWaveDto;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.configpolicy.api.TrackingPresencePolicyView;
import com.quickfix.dispatch.api.DispatchOfferActionService;
import com.quickfix.dispatch.domain.DispatchCandidateContext;
import com.quickfix.dispatch.domain.DispatchRoundEntity;
import com.quickfix.dispatch.domain.DispatchRoundStatus;
import com.quickfix.dispatch.domain.EligibilityDecision;
import com.quickfix.dispatch.domain.RankedDispatchCandidate;
import com.quickfix.dispatch.domain.TechnicianEligibilityEvaluator;
import com.quickfix.dispatch.domain.TechnicianOfferEntity;
import com.quickfix.dispatch.domain.TechnicianOfferStatus;
import com.quickfix.dispatch.domain.TechnicianRankingStrategy;
import com.quickfix.dispatch.repository.DispatchRoundRepository;
import com.quickfix.dispatch.repository.TechnicianOfferRepository;
import com.quickfix.dispatch.web.dto.AdminOpenRequestSummaryDto;
import com.quickfix.dispatch.web.dto.AdminRequestDetailDto;
import com.quickfix.dispatch.web.dto.TechnicianJobDto;
import com.quickfix.dispatch.web.dto.TechnicianOfferDto;
import com.quickfix.presence.api.LocationMode;
import com.quickfix.presence.api.LocationState;
import com.quickfix.presence.api.OnlineTechnicianPresenceDto;
import com.quickfix.presence.api.PostGisCandidateDistanceDto;
import com.quickfix.presence.api.PresenceStateService;
import com.quickfix.presence.api.PresenceStatus;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.events.BookingCancelledEvent;
import com.quickfix.shared.events.BookingDispatchStatusChangedEvent;
import com.quickfix.shared.security.AuthenticatedPrincipal;
import com.quickfix.technician.api.TechnicianCancellationResultDto;
import com.quickfix.technician.api.TechnicianDispatchLookupService;
import com.quickfix.technician.api.TechnicianDispatchProfileDto;
import com.quickfix.technician.api.TechnicianTrackingSummaryDto;
import com.quickfix.tracking.api.CustomerTrackingService;
import com.quickfix.tracking.api.IssuedTrackingTokenDto;
import com.quickfix.whatsapp.api.WhatsAppNotificationService;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Core Phase 5 hyperlocal dispatch engine:
 * - Operating-hours gate and cancelled-booking guard
 * - Progressive wave dispatch persisted in dispatch_rounds / technician_offers
 * - Multi-instance safe worker claiming via FOR UPDATE SKIP LOCKED
 * - Atomic single-winner acceptance using a single conditional SQL UPDATE
 * - Reassignment with permanent exclusion of declined/expired/cancelled candidates
 * - NO_TECHNICIAN fallback with customer "retry", admin alert queue, and audited manual assignment
 */
@Service
public class DispatchEngineService implements DispatchOfferActionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DispatchEngineService.class);
    private static final int WORKER_BATCH_LIMIT = 20;

    private final BookingDispatchPort bookingDispatchPort;
    private final OperationalPolicyLookupService policyLookupService;
    private final PresenceStateService presenceStateService;
    private final TechnicianDispatchLookupService technicianLookupService;
    private final TechnicianEligibilityEvaluator eligibilityEvaluator;
    private final TechnicianRankingStrategy rankingStrategy;
    private final DispatchRoundRepository roundRepository;
    private final TechnicianOfferRepository offerRepository;
    private final CustomerTrackingService customerTrackingService;
    private final WhatsAppNotificationService whatsAppNotificationService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    @SuppressWarnings("checkstyle:ParameterNumber")
    public DispatchEngineService(
            BookingDispatchPort bookingDispatchPort,
            OperationalPolicyLookupService policyLookupService,
            PresenceStateService presenceStateService,
            TechnicianDispatchLookupService technicianLookupService,
            TechnicianEligibilityEvaluator eligibilityEvaluator,
            TechnicianRankingStrategy rankingStrategy,
            DispatchRoundRepository roundRepository,
            TechnicianOfferRepository offerRepository,
            CustomerTrackingService customerTrackingService,
            WhatsAppNotificationService whatsAppNotificationService,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.bookingDispatchPort = bookingDispatchPort;
        this.policyLookupService = policyLookupService;
        this.presenceStateService = presenceStateService;
        this.technicianLookupService = technicianLookupService;
        this.eligibilityEvaluator = eligibilityEvaluator;
        this.rankingStrategy = rankingStrategy;
        this.roundRepository = roundRepository;
        this.offerRepository = offerRepository;
        this.customerTrackingService = customerTrackingService;
        this.whatsAppNotificationService = whatsAppNotificationService;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void onBookingCancelled(BookingCancelledEvent event) {
        Instant now = Instant.now(clock);
        closeActiveRoundsAndOffers(event.serviceRequestId(), "BOOKING_CANCELLED", now);
        publishBookingStatus(
                event.serviceRequestId(), event.bookingCode(), BookingStatus.CANCELLED.name(), null, 0, now);
    }

    /**
     * Multi-instance safe scheduled sweep: starts due CREATED bookings inside operating hours
     * and expires elapsed ACTIVE waves to advance or transition to NO_TECHNICIAN.
     */
    @Transactional
    public WorkerSweepResult processDueDispatchWork() {
        Instant now = Instant.now(clock);
        DispatchPolicyView policy = policyLookupService.resolveDispatchPolicy(now);
        int started = 0;
        int expiredWaves = 0;

        if (isWithinOperatingHours(policy, now)) {
            List<UUID> dueRequestIds = bookingDispatchPort.lockDueCreatedRequestIdsForDispatch(now, WORKER_BATCH_LIMIT);
            for (UUID requestId : dueRequestIds) {
                if (triggerDispatchIfEligible(requestId)) {
                    started++;
                }
            }
        }

        List<DispatchRoundEntity> expiredRounds = roundRepository.lockExpiredActiveRounds(now, WORKER_BATCH_LIMIT);
        for (DispatchRoundEntity round : expiredRounds) {
            expireRoundAndAdvance(round, policy, now);
            expiredWaves++;
        }

        return new WorkerSweepResult(started, expiredWaves);
    }

    /**
     * Starts dispatch for a CREATED, REASSIGNING, or DISPATCHING booking when inside operating hours.
     * Never dispatches CANCELLED bookings or bookings scheduled for a future time.
     */
    @Transactional
    public boolean triggerDispatchIfEligible(UUID requestId) {
        Instant now = Instant.now(clock);
        Optional<BookingDispatchView> bookingOpt = bookingDispatchPort.findRequestView(requestId);
        if (bookingOpt.isEmpty()) {
            LOGGER.warn("Dispatch skip {}: booking not found", requestId);
            return false;
        }
        BookingDispatchView booking = bookingOpt.get();
        if (booking.status() == BookingStatus.CANCELLED
                || booking.status() == BookingStatus.ASSIGNED
                || booking.status() == BookingStatus.EN_ROUTE
                || booking.status() == BookingStatus.ARRIVED
                || booking.status() == BookingStatus.COMPLETED) {
            LOGGER.warn("Dispatch skip {}: terminal/assigned status={}", requestId, booking.status());
            return false;
        }
        if (booking.status() != BookingStatus.CREATED
                && booking.status() != BookingStatus.REASSIGNING
                && booking.status() != BookingStatus.DISPATCHING) {
            LOGGER.warn("Dispatch skip {}: non-dispatchable status={}", requestId, booking.status());
            return false;
        }
        if (booking.scheduledFor() != null && booking.scheduledFor().isAfter(now)) {
            LOGGER.warn("Dispatch skip {}: scheduledFor={} after now={}", requestId, booking.scheduledFor(), now);
            return false;
        }

        DispatchPolicyView policy = policyLookupService.resolveDispatchPolicy(now);
        if (!isWithinOperatingHours(policy, now)) {
            LOGGER.warn(
                    "Dispatch skip {}: outside operating hours {}-{} ({})",
                    requestId,
                    policy.operatingStartLocal(),
                    policy.operatingEndLocal(),
                    policy.timezone());
            return false;
        }

        if (!roundRepository
                .findByServiceRequestIdAndStatus(requestId, DispatchRoundStatus.ACTIVE)
                .isEmpty()) {
            LOGGER.warn("Dispatch skip {}: active round already exists", requestId);
            return false;
        }

        int nextRoundNumber = roundRepository.findMaxRoundNumber(requestId) + 1;
        if (booking.status() != BookingStatus.DISPATCHING) {
            booking = bookingDispatchPort.transitionToDispatching(requestId, policy.id(), policy.version(), 1, now);
            whatsAppNotificationService.sendCustomerDispatchSearching(
                    new WhatsAppNotificationService.CustomerDispatchSearchingCommand(
                            booking.id(),
                            booking.bookingCode(),
                            booking.customerPhoneE164(),
                            booking.preferredLanguage()));
            publishBookingStatus(booking.id(), booking.bookingCode(), BookingStatus.DISPATCHING.name(), null, 1, now);
        }

        return executeWaveSequence(booking, policy, nextRoundNumber, 1, now);
    }

    @Transactional(readOnly = true)
    public List<TechnicianOfferDto> listPendingOffersForTechnician(UUID technicianId) {
        Instant now = Instant.now(clock);
        return offerRepository
                .findByTechnicianIdAndStatusOrderByExpiresAtAsc(technicianId, TechnicianOfferStatus.PENDING)
                .stream()
                .filter(o -> !o.isExpiredAt(now))
                .map(offer -> {
                    BookingDispatchView booking = bookingDispatchPort
                            .findRequestView(offer.getServiceRequestId())
                            .orElse(null);
                    if (booking == null) {
                        return null;
                    }
                    long remaining = Math.max(
                            0L, Duration.between(now, offer.getExpiresAt()).getSeconds());
                    return new TechnicianOfferDto(
                            offer.getId(),
                            booking.id(),
                            booking.bookingCode(),
                            booking.serviceName(),
                            booking.issueDescription(),
                            booking.localitySummary(),
                            booking.visitFeePaise(),
                            booking.visitFeeIsPlaceholder(),
                            offer.getWaveNumber(),
                            offer.getDistanceMeters(),
                            offer.isUsedLiveGps(),
                            offer.getStatus().name(),
                            offer.getOfferedAt(),
                            offer.getExpiresAt(),
                            remaining);
                })
                .filter(dto -> dto != null)
                .toList();
    }

    @Transactional
    public TechnicianJobDto acceptOffer(UUID offerId, UUID technicianId, String channel) {
        Instant now = Instant.now(clock);
        // Validate without locking technician_offers first so concurrent accepts always acquire
        // locks in strict parent->child order (service_requests THEN technician_offers),
        // eliminating any AB-BA PostgreSQL deadlock under simultaneous acceptance races.
        TechnicianOfferEntity offerSnapshot = offerRepository
                .findById(offerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offer not found"));

        if (!offerSnapshot.getTechnicianId().equals(technicianId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OFFER_ACCESS_DENIED", "Offer belongs to another technician");
        }
        if (offerSnapshot.getStatus() != TechnicianOfferStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OFFER_NOT_PENDING",
                    "Offer cannot be accepted in status " + offerSnapshot.getStatus());
        }
        if (offerSnapshot.isExpiredAt(now)) {
            offerSnapshot.markExpired(now);
            offerRepository.save(offerSnapshot);
            throw new ApiException(HttpStatus.CONFLICT, "OFFER_EXPIRED", "Offer deadline has already expired");
        }
        if (bookingDispatchPort.hasActiveAssignedJob(technicianId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "TECHNICIAN_ALREADY_BUSY",
                    "Cannot accept a new offer while assigned to an active job");
        }

        UUID requestId = offerSnapshot.getServiceRequestId();
        // Single conditional SQL UPDATE guarantees exactly one winner under concurrency (Plan §6.4)
        boolean won = bookingDispatchPort.atomicAssignTechnician(requestId, technicianId, now);
        if (!won) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OFFER_ALREADY_TAKEN",
                    "Another technician has already accepted this request or the booking was cancelled");
        }

        // Now holding the service_requests row lock: re-verify the winning offer row under lock
        // (if expired/declined in the meantime, throwing rolls back the service_requests assignment).
        TechnicianOfferEntity lockedOffer = offerRepository
                .findByIdForUpdate(offerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offer not found"));
        if (lockedOffer.getStatus() != TechnicianOfferStatus.PENDING || lockedOffer.isExpiredAt(now)) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "OFFER_NOT_PENDING", "Offer is no longer pending or has expired");
        }
        lockedOffer.markAccepted(channel, now);
        offerRepository.saveAndFlush(lockedOffer);

        // Close all competing pending offers and active rounds for this booking
        offerRepository.markCompetingOffersLost(requestId, lockedOffer.getId(), now);
        for (DispatchRoundEntity round :
                roundRepository.findByServiceRequestIdAndStatus(requestId, DispatchRoundStatus.ACTIVE)) {
            round.markAccepted(now);
            roundRepository.save(round);
        }

        BookingDispatchView assignedBooking = finalizeAssignmentSideEffects(
                requestId, technicianId, channel, "Technician accepted dispatch offer", null, now);
        return toTechnicianJobDto(assignedBooking);
    }

    @Transactional
    public void declineOffer(UUID offerId, UUID technicianId, String reason, String channel) {
        Instant now = Instant.now(clock);
        TechnicianOfferEntity offer = offerRepository
                .findByIdForUpdate(offerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND", "Offer not found"));

        if (!offer.getTechnicianId().equals(technicianId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OFFER_ACCESS_DENIED", "Offer belongs to another technician");
        }
        if (offer.getStatus() != TechnicianOfferStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "OFFER_NOT_PENDING",
                    "Offer cannot be declined in status " + offer.getStatus());
        }

        String safeReason = (reason == null || reason.isBlank()) ? "Declined by technician" : reason.trim();
        offer.markDeclined(channel, safeReason, now);
        offerRepository.save(offer);

        auditService.record(new AuditEventCommand(
                technicianId,
                "TECHNICIAN",
                "DISPATCH_OFFER_DECLINED",
                "TECHNICIAN_OFFER",
                offer.getId().toString(),
                Map.of("status", TechnicianOfferStatus.PENDING.name()),
                Map.of("status", TechnicianOfferStatus.DECLINED.name(), "channel", channel),
                safeReason,
                channel,
                null));

        // If every offer in the active round has been declined/expired, advance immediately to next wave
        boolean anyPendingInRound = offerRepository.findByDispatchRoundId(offer.getDispatchRoundId()).stream()
                .anyMatch(o -> o.getStatus() == TechnicianOfferStatus.PENDING);
        if (!anyPendingInRound) {
            roundRepository.findById(offer.getDispatchRoundId()).ifPresent(round -> {
                if (round.getStatus() == DispatchRoundStatus.ACTIVE) {
                    DispatchPolicyView policy = policyLookupService.resolveDispatchPolicy(now);
                    expireRoundAndAdvance(round, policy, now);
                }
            });
        }
    }

    @Transactional(readOnly = true)
    public List<TechnicianJobDto> listJobsForTechnician(UUID technicianId) {
        return bookingDispatchPort.listJobsForTechnician(technicianId).stream()
                .map(this::toTechnicianJobDto)
                .toList();
    }

    @Transactional
    public TechnicianJobDto updateTechnicianJobStatus(
            UUID requestId, UUID technicianId, BookingStatus targetStatus, String sourceIp) {
        Instant now = Instant.now(clock);
        BookingDispatchView updated =
                bookingDispatchPort.transitionAssignedJobStatus(requestId, technicianId, targetStatus, now);

        if (targetStatus == BookingStatus.EN_ROUTE) {
            presenceStateService.setJobLocationMode(technicianId, LocationMode.EN_ROUTE);
        } else if (targetStatus == BookingStatus.ARRIVED) {
            presenceStateService.setJobLocationMode(technicianId, LocationMode.ARRIVED);
        }

        String techFirstName = technicianLookupService
                .findTechnicianSummary(technicianId)
                .map(TechnicianTrackingSummaryDto::firstName)
                .orElse("Technician");
        String trackingUrl = targetStatus == BookingStatus.EN_ROUTE
                ? customerTrackingService.issueTokenForBooking(requestId, now).trackingUrl()
                : "";

        whatsAppNotificationService.sendCustomerStatusUpdate(
                new WhatsAppNotificationService.CustomerStatusUpdateCommand(
                        updated.id(),
                        updated.bookingCode(),
                        updated.customerPhoneE164(),
                        updated.preferredLanguage(),
                        targetStatus.name(),
                        techFirstName,
                        trackingUrl));

        publishBookingStatus(
                updated.id(), updated.bookingCode(), updated.status().name(), technicianId, updated.currentWave(), now);

        auditService.record(new AuditEventCommand(
                technicianId,
                "TECHNICIAN",
                "JOB_STATUS_UPDATED_" + targetStatus.name(),
                "SERVICE_REQUEST",
                requestId.toString(),
                null,
                Map.of("status", targetStatus.name()),
                "Technician updated active job status to " + targetStatus.name(),
                sourceIp,
                null));

        return toTechnicianJobDto(updated);
    }

    @Transactional
    public TechnicianCancellationResultDto cancelAssignedJobByTechnician(
            UUID requestId, UUID technicianId, String reason, String sourceIp) {
        Instant now = Instant.now(clock);
        String safeReason = reason.trim();
        BookingDispatchView reassigning = bookingDispatchPort.markReassigning(requestId, technicianId, safeReason, now);

        // Revoke old customer tracking token and release technician from BUSY
        customerTrackingService.revokeTokensForBooking(requestId, "TECHNICIAN_CANCELLED_REASSIGNING", now);
        presenceStateService.releaseTechnicianFromJob(technicianId);

        // Mark technician's accepted offer CANCELLED so they are permanently excluded from this booking
        for (TechnicianOfferEntity offer :
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(requestId)) {
            if (offer.getTechnicianId().equals(technicianId) && offer.getStatus() == TechnicianOfferStatus.ACCEPTED) {
                offer.markCancelled("PORTAL", safeReason, now);
                offerRepository.save(offer);
            }
        }

        TechnicianCancellationResultDto reliabilityResult =
                technicianLookupService.recordPostAcceptanceCancellation(technicianId, requestId, safeReason, now);

        whatsAppNotificationService.sendCustomerStatusUpdate(
                new WhatsAppNotificationService.CustomerStatusUpdateCommand(
                        reassigning.id(),
                        reassigning.bookingCode(),
                        reassigning.customerPhoneE164(),
                        reassigning.preferredLanguage(),
                        BookingStatus.REASSIGNING.name(),
                        null,
                        null));

        auditService.record(new AuditEventCommand(
                technicianId,
                "TECHNICIAN",
                "TECHNICIAN_CANCELLED_ASSIGNED_JOB",
                "SERVICE_REQUEST",
                requestId.toString(),
                Map.of("assignedTechnicianId", technicianId.toString()),
                Map.of(
                        "status",
                        BookingStatus.REASSIGNING.name(),
                        "cancellationsIn7Days",
                        reliabilityResult.cancellationsInLast7Days(),
                        "adminReviewOpened",
                        reliabilityResult.adminReviewOpened()),
                safeReason,
                sourceIp,
                null));

        publishBookingStatus(
                reassigning.id(),
                reassigning.bookingCode(),
                BookingStatus.REASSIGNING.name(),
                null,
                reassigning.currentWave(),
                now);

        // Trigger a fresh reassignment dispatch round excluding all previously declined/expired/cancelled techs
        triggerDispatchIfEligible(requestId);
        return reliabilityResult;
    }

    @Transactional
    public AdminRequestDetailDto manualAssignByAdmin(
            UUID requestId, UUID technicianId, String reason, AuthenticatedPrincipal admin, String sourceIp) {
        Instant now = Instant.now(clock);
        if (bookingDispatchPort.hasActiveAssignedJob(technicianId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "TECHNICIAN_ALREADY_BUSY",
                    "Selected technician already has an active assigned job");
        }
        technicianLookupService
                .findTechnicianSummary(technicianId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "TECHNICIAN_NOT_FOUND", "Technician not found"));

        closeActiveRoundsAndOffers(requestId, "ADMIN_MANUAL_ASSIGN", now);

        boolean assigned = bookingDispatchPort.atomicManualAssignTechnician(requestId, technicianId, now);
        if (!assigned) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "MANUAL_ASSIGN_CONFLICT",
                    "Request is already assigned, cancelled, or not eligible for manual assignment");
        }

        finalizeAssignmentSideEffects(requestId, technicianId, "ADMIN_MANUAL", reason.trim(), admin, now);
        return getAdminRequestDetail(requestId);
    }

    @Transactional
    public AdminRequestDetailDto adminRetryNoTechnician(UUID requestId, AuthenticatedPrincipal admin, String sourceIp) {
        Instant now = Instant.now(clock);
        BookingDispatchView restarted = bookingDispatchPort.adminRetryNoTechnicianBooking(requestId, now);
        auditService.record(new AuditEventCommand(
                admin.userId(),
                admin.role().name(),
                "ADMIN_RETRY_NO_TECHNICIAN_DISPATCH",
                "SERVICE_REQUEST",
                requestId.toString(),
                Map.of("status", BookingStatus.NO_TECHNICIAN.name()),
                Map.of("status", BookingStatus.DISPATCHING.name()),
                "Admin restarted dispatch for NO_TECHNICIAN booking",
                sourceIp,
                admin.sessionId()));
        triggerDispatchIfEligible(restarted.id());
        return getAdminRequestDetail(requestId);
    }

    @Transactional(readOnly = true)
    public List<AdminOpenRequestSummaryDto> listOpenRequestsForAdmin() {
        return mapAdminRequestSummaries(bookingDispatchPort.listOpenRequestsForOperations());
    }

    @Transactional(readOnly = true)
    public List<AdminOpenRequestSummaryDto> listNoTechnicianAlertsForAdmin() {
        return mapAdminRequestSummaries(bookingDispatchPort.listNoTechnicianAlerts());
    }

    @Transactional(readOnly = true)
    public AdminRequestDetailDto getAdminRequestDetail(UUID requestId) {
        BookingDispatchView booking = bookingDispatchPort
                .findRequestView(requestId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking request not found"));
        List<DispatchRoundEntity> rounds =
                roundRepository.findByServiceRequestIdOrderByRoundNumberDescWaveNumberDesc(requestId);
        List<TechnicianOfferEntity> offers =
                offerRepository.findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(requestId);

        Map<UUID, String> names = new HashMap<>();
        String assignedName = booking.assignedTechnicianId() == null
                ? null
                : resolveTechnicianName(booking.assignedTechnicianId(), names);

        List<AdminRequestDetailDto.DispatchRoundDto> roundDtos = rounds.stream()
                .map(r -> new AdminRequestDetailDto.DispatchRoundDto(
                        r.getId(),
                        r.getRoundNumber(),
                        r.getWaveNumber(),
                        r.getMinRadiusKm(),
                        r.getMaxRadiusKm(),
                        r.getStatus().name(),
                        r.getOffersSentCount(),
                        r.getStartedAt(),
                        r.getExpiresAt(),
                        r.getCompletedAt()))
                .toList();

        List<AdminRequestDetailDto.OfferHistoryDto> offerDtos = offers.stream()
                .map(o -> new AdminRequestDetailDto.OfferHistoryDto(
                        o.getId(),
                        o.getDispatchRoundId(),
                        o.getTechnicianId(),
                        resolveTechnicianName(o.getTechnicianId(), names),
                        o.getWaveNumber(),
                        o.getRankPosition(),
                        o.getDistanceMeters(),
                        o.isUsedLiveGps(),
                        o.getStatus().name(),
                        o.getResponseChannel(),
                        o.getDeclineReason(),
                        o.getOfferedAt(),
                        o.getExpiresAt(),
                        o.getRespondedAt()))
                .toList();

        return new AdminRequestDetailDto(
                booking.id(),
                booking.bookingCode(),
                booking.status().name(),
                booking.serviceName(),
                booking.issueDescription(),
                booking.localitySummary(),
                booking.fullAddressLine(),
                booking.landmark(),
                booking.pincode(),
                booking.latitude(),
                booking.longitude(),
                booking.visitFeePaise(),
                booking.visitFeeIsPlaceholder(),
                booking.currentWave(),
                booking.reassignmentCount(),
                booking.assignedTechnicianId(),
                assignedName,
                booking.assignedAt(),
                booking.enRouteAt(),
                booking.arrivedAt(),
                booking.noTechnicianAt(),
                booking.createdAt(),
                roundDtos,
                offerDtos);
    }

    @Override
    @Transactional
    public OfferActionOutcomeDto acceptOfferFromWhatsApp(UUID offerId, UUID technicianId) {
        try {
            TechnicianJobDto job = acceptOffer(offerId, technicianId, "WHATSAPP");
            return new OfferActionOutcomeDto(true, job.bookingCode(), "ACCEPTED");
        } catch (ApiException ex) {
            return new OfferActionOutcomeDto(false, "", ex.getCode());
        }
    }

    @Override
    @Transactional
    public OfferActionOutcomeDto declineOfferFromWhatsApp(UUID offerId, UUID technicianId, String reason) {
        try {
            TechnicianOfferEntity offer = offerRepository.findById(offerId).orElse(null);
            String code = offer == null
                    ? ""
                    : bookingDispatchPort
                            .findRequestView(offer.getServiceRequestId())
                            .map(BookingDispatchView::bookingCode)
                            .orElse("");
            declineOffer(offerId, technicianId, reason, "WHATSAPP");
            return new OfferActionOutcomeDto(true, code, "DECLINED");
        } catch (ApiException ex) {
            return new OfferActionOutcomeDto(false, "", ex.getCode());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findLatestPendingOfferIdForTechnician(UUID technicianId) {
        return offerRepository
                .findFirstByTechnicianIdAndStatusAndExpiresAtAfterOrderByOfferedAtDesc(
                        technicianId, TechnicianOfferStatus.PENDING, Instant.now(clock))
                .map(TechnicianOfferEntity::getId);
    }

    @Override
    @Transactional
    public Optional<String> retryCustomerNoTechnicianBooking(UUID customerId) {
        Instant now = Instant.now(clock);
        Optional<BookingDispatchView> latest = bookingDispatchPort.findLatestNoTechnicianRequestForCustomer(customerId);
        if (latest.isEmpty()) {
            return Optional.empty();
        }
        BookingDispatchView restarted =
                bookingDispatchPort.retryNoTechnicianBooking(latest.get().id(), customerId, now);
        auditService.record(new AuditEventCommand(
                null,
                "CUSTOMER",
                "CUSTOMER_RETRIED_NO_TECHNICIAN_BOOKING",
                "SERVICE_REQUEST",
                restarted.id().toString(),
                Map.of("status", BookingStatus.NO_TECHNICIAN.name()),
                Map.of("status", BookingStatus.DISPATCHING.name()),
                "Customer replied RETRY via WhatsApp",
                "whatsapp",
                null));
        triggerDispatchIfEligible(restarted.id());
        return Optional.of(restarted.bookingCode());
    }

    private void expireRoundAndAdvance(DispatchRoundEntity round, DispatchPolicyView policy, Instant now) {
        List<TechnicianOfferEntity> offers = offerRepository.findByDispatchRoundId(round.getId());
        for (TechnicianOfferEntity offer : offers) {
            if (offer.getStatus() == TechnicianOfferStatus.PENDING) {
                offer.markExpired(now);
                offerRepository.save(offer);
            }
        }
        round.markExpired(now);
        roundRepository.save(round);

        Optional<BookingDispatchView> bookingOpt = bookingDispatchPort.findRequestView(round.getServiceRequestId());
        if (bookingOpt.isEmpty()) {
            return;
        }
        BookingDispatchView booking = bookingOpt.get();
        if (booking.status() == BookingStatus.ASSIGNED
                || booking.status() == BookingStatus.EN_ROUTE
                || booking.status() == BookingStatus.ARRIVED
                || booking.status() == BookingStatus.CANCELLED
                || booking.status() == BookingStatus.NO_TECHNICIAN) {
            return;
        }

        if (!isWithinOperatingHours(policy, now)) {
            return;
        }

        int nextWave = round.getWaveNumber() + 1;
        executeWaveSequence(booking, policy, round.getRoundNumber(), nextWave, now);
    }

    private boolean executeWaveSequence(
            BookingDispatchView booking,
            DispatchPolicyView policy,
            int roundNumber,
            int startingWaveNumber,
            Instant now) {
        List<DispatchWaveDto> effectiveWaves = buildEffectiveWaves(policy);
        TrackingPresencePolicyView trackingPolicy = policyLookupService.resolveTrackingPresencePolicy(now);
        Instant freshAfter = now.minusSeconds(trackingPolicy.staleThresholdSeconds());

        for (int idx = startingWaveNumber - 1; idx < effectiveWaves.size(); idx++) {
            DispatchWaveDto wave = effectiveWaves.get(idx);
            int waveNumber = idx + 1;
            List<RankedDispatchCandidate> ranked = selectCandidatesForWave(booking, policy, wave, freshAfter, now);
            int limit = Math.max(1, policy.batchSize());
            List<RankedDispatchCandidate> batch = ranked.size() > limit ? ranked.subList(0, limit) : ranked;

            if (batch.isEmpty()) {
                roundRepository.save(new DispatchRoundEntity(
                        UUID.randomUUID(),
                        booking.id(),
                        roundNumber,
                        waveNumber,
                        wave.minKm(),
                        wave.maxKm(),
                        DispatchRoundStatus.EXHAUSTED,
                        policy.id(),
                        policy.version(),
                        now,
                        now,
                        0));
                continue;
            }

            if (booking.status() == BookingStatus.OFFERED) {
                booking = bookingDispatchPort.transitionToDispatching(
                        booking.id(), policy.id(), policy.version(), waveNumber, now);
            }

            Instant expiresAt = now.plusSeconds(policy.offerWindowSeconds());
            UUID roundId = UUID.randomUUID();
            roundRepository.save(new DispatchRoundEntity(
                    roundId,
                    booking.id(),
                    roundNumber,
                    waveNumber,
                    wave.minKm(),
                    wave.maxKm(),
                    DispatchRoundStatus.ACTIVE,
                    policy.id(),
                    policy.version(),
                    now,
                    expiresAt,
                    batch.size()));

            int rank = 1;
            for (RankedDispatchCandidate candidate : batch) {
                UUID offerId = UUID.randomUUID();
                offerRepository.save(new TechnicianOfferEntity(
                        offerId,
                        roundId,
                        booking.id(),
                        candidate.candidate().technicianId(),
                        waveNumber,
                        rank++,
                        candidate.distanceMeters(),
                        candidate.usedLiveGps(),
                        now,
                        expiresAt));
                technicianLookupService.recordOfferSent(candidate.candidate().technicianId(), now);
                whatsAppNotificationService.sendTechnicianOfferAlert(
                        new WhatsAppNotificationService.TechnicianOfferAlertCommand(
                                offerId,
                                booking.id(),
                                booking.bookingCode(),
                                candidate.candidate().phoneE164(),
                                candidate.candidate().preferredLanguage(),
                                booking.serviceName(),
                                booking.issueDescription(),
                                booking.localitySummary(),
                                booking.visitFeePaise(),
                                booking.visitFeeIsPlaceholder(),
                                policy.offerWindowSeconds(),
                                expiresAt));
            }

            booking = bookingDispatchPort.transitionToOffered(booking.id(), waveNumber, now);
            publishBookingStatus(
                    booking.id(), booking.bookingCode(), BookingStatus.OFFERED.name(), null, waveNumber, now);
            return true;
        }

        // All waves exhausted without acceptance -> NO_TECHNICIAN (FD-17: charge nothing, notify customer, alert admin)
        BookingDispatchView noTech = bookingDispatchPort.markNoTechnician(booking.id(), now);
        whatsAppNotificationService.sendCustomerNoTechnician(
                new WhatsAppNotificationService.CustomerNoTechnicianCommand(
                        noTech.id(), noTech.bookingCode(), noTech.customerPhoneE164(), noTech.preferredLanguage()));
        publishBookingStatus(
                noTech.id(), noTech.bookingCode(), BookingStatus.NO_TECHNICIAN.name(), null, noTech.currentWave(), now);
        auditService.record(new AuditEventCommand(
                null,
                "SYSTEM",
                "BOOKING_NO_TECHNICIAN_FALLBACK",
                "SERVICE_REQUEST",
                noTech.id().toString(),
                null,
                Map.of("status", BookingStatus.NO_TECHNICIAN.name(), "wavesAttempted", effectiveWaves.size()),
                "No technician accepted across all configured dispatch waves; moved to NO_TECHNICIAN alert queue",
                "dispatch-worker",
                null));
        return false;
    }

    private List<RankedDispatchCandidate> selectCandidatesForWave(
            BookingDispatchView booking,
            DispatchPolicyView policy,
            DispatchWaveDto wave,
            Instant freshAfter,
            Instant now) {
        List<TechnicianDispatchProfileDto> profiles = technicianLookupService.findCandidateProfilesForServiceAndArea(
                booking.serviceId(), booking.serviceAreaId(), now);
        if (profiles.isEmpty()) {
            return List.of();
        }

        Set<UUID> excludedTechIds =
                new HashSet<>(offerRepository.findPreviouslyNotifiedOrExcludedTechnicianIds(booking.id()));
        Map<UUID, OnlineTechnicianPresenceDto> presenceByTech =
                presenceStateService.listTechniciansWithCoordinates().stream()
                        .collect(Collectors.toMap(OnlineTechnicianPresenceDto::technicianId, p -> p, (a, b) -> a));

        Map<UUID, PostGisCandidateDistanceDto> postGisByTech = new HashMap<>();
        if (booking.latitude() != null && booking.longitude() != null) {
            // Expanding radius up to wave.maxKm(): previously notified/declined/expired/cancelled
            // technicians are already permanently excluded via excludedTechIds, so closer un-notified
            // technicians behind a previous wave's batch_size cap remain eligible in later waves.
            List<PostGisCandidateDistanceDto> postGisMatches = presenceStateService.findFreshPostGisCandidates(
                    booking.latitude(), booking.longitude(), 0.0, wave.maxKm() * 1000.0, freshAfter, now);
            for (PostGisCandidateDistanceDto m : postGisMatches) {
                postGisByTech.put(m.technicianId(), m);
            }
        }

        List<DispatchCandidateContext> eligible = new ArrayList<>();
        for (TechnicianDispatchProfileDto p : profiles) {
            OnlineTechnicianPresenceDto pres = presenceByTech.get(p.technicianId());
            PostGisCandidateDistanceDto postGis = postGisByTech.get(p.technicianId());
            boolean hasActiveJob = bookingDispatchPort.hasActiveAssignedJob(p.technicianId());
            boolean locationFresh = pres != null
                    && pres.online()
                    && !pres.stale()
                    && pres.locationAt() != null
                    && !pres.locationAt().isBefore(freshAfter)
                    && (pres.locationState() == LocationState.LIVE || pres.locationState() == LocationState.DEGRADED);

            DispatchCandidateContext ctx = new DispatchCandidateContext(
                    p.technicianId(),
                    p.displayName(),
                    p.phoneE164(),
                    p.preferredLanguage(),
                    p.accountStatus(),
                    p.verificationStatus(),
                    p.activeStatus(),
                    p.hasVerifiedSkill(),
                    p.coversServiceArea(),
                    pres != null && pres.online(),
                    pres != null ? pres.onlineUntil() : null,
                    pres != null ? pres.status() : PresenceStatus.OFFLINE,
                    pres != null ? pres.locationState() : LocationState.STOPPED,
                    locationFresh,
                    postGis != null ? postGis.distanceMeters() : null,
                    p.baseLatitude(),
                    p.baseLongitude(),
                    hasActiveJob,
                    excludedTechIds.contains(p.technicianId()),
                    p.recentCancellations7d(),
                    p.ratingAvgX100(),
                    p.reliabilityReviewRequired(),
                    p.lastOfferedAt(),
                    p.lastAssignedAt());

            EligibilityDecision decision = eligibilityEvaluator.evaluate(ctx, policy.allowOffersWithoutFreshGps(), now);
            if (decision.eligible()) {
                eligible.add(ctx);
            }
        }

        return rankingStrategy.rankForWave(
                eligible,
                booking.latitude(),
                booking.longitude(),
                0,
                wave.maxKm(),
                policy.allowOffersWithoutFreshGps());
    }

    private List<DispatchWaveDto> buildEffectiveWaves(DispatchPolicyView policy) {
        List<DispatchWaveDto> sorted = policy.waves().stream()
                .sorted(Comparator.comparingInt(DispatchWaveDto::wave))
                .toList();
        List<DispatchWaveDto> result = new ArrayList<>(sorted);
        int highestMax = sorted.isEmpty() ? 0 : sorted.getLast().maxKm();
        if (policy.maxRadiusKm() > highestMax) {
            result.add(new DispatchWaveDto(result.size() + 1, highestMax, policy.maxRadiusKm()));
        }
        return result;
    }

    private BookingDispatchView finalizeAssignmentSideEffects(
            UUID requestId,
            UUID technicianId,
            String channel,
            String reason,
            AuthenticatedPrincipal admin,
            Instant now) {
        presenceStateService.markTechnicianBusy(technicianId, requestId);
        technicianLookupService.recordAssignmentWon(technicianId, now);
        IssuedTrackingTokenDto token = customerTrackingService.issueTokenForBooking(requestId, now);

        BookingDispatchView booking = bookingDispatchPort
                .findRequestView(requestId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking request not found"));
        String techFirstName = technicianLookupService
                .findTechnicianSummary(technicianId)
                .map(TechnicianTrackingSummaryDto::firstName)
                .orElse("Technician");

        whatsAppNotificationService.sendCustomerTechnicianAssigned(
                new WhatsAppNotificationService.CustomerTechnicianAssignedCommand(
                        booking.id(),
                        booking.bookingCode(),
                        booking.customerPhoneE164(),
                        booking.preferredLanguage(),
                        techFirstName,
                        booking.serviceName(),
                        token.trackingUrl()));

        publishBookingStatus(
                booking.id(),
                booking.bookingCode(),
                BookingStatus.ASSIGNED.name(),
                technicianId,
                booking.currentWave(),
                now);

        auditService.record(new AuditEventCommand(
                admin != null ? admin.userId() : technicianId,
                admin != null ? admin.role().name() : "TECHNICIAN",
                admin != null ? "ADMIN_MANUAL_ASSIGNMENT" : "DISPATCH_OFFER_ACCEPTED",
                "SERVICE_REQUEST",
                booking.id().toString(),
                null,
                Map.of(
                        "status",
                        BookingStatus.ASSIGNED.name(),
                        "assignedTechnicianId",
                        technicianId.toString(),
                        "channel",
                        channel),
                reason,
                channel,
                admin != null ? admin.sessionId() : null));

        return booking;
    }

    private void closeActiveRoundsAndOffers(UUID requestId, String reason, Instant now) {
        for (DispatchRoundEntity round :
                roundRepository.findByServiceRequestIdAndStatus(requestId, DispatchRoundStatus.ACTIVE)) {
            round.markCancelled(now);
            roundRepository.save(round);
        }
        for (TechnicianOfferEntity offer :
                offerRepository.findByServiceRequestIdAndStatus(requestId, TechnicianOfferStatus.PENDING)) {
            offer.markCancelled("SYSTEM", reason, now);
            offerRepository.save(offer);
        }
    }

    private void publishBookingStatus(
            UUID requestId, String bookingCode, String status, UUID assignedTechId, int wave, Instant now) {
        eventPublisher.publishEvent(
                new BookingDispatchStatusChangedEvent(requestId, bookingCode, status, assignedTechId, wave, now));
    }

    private List<AdminOpenRequestSummaryDto> mapAdminRequestSummaries(List<BookingDispatchView> views) {
        Map<UUID, String> names = new HashMap<>();
        return views.stream()
                .map(r -> new AdminOpenRequestSummaryDto(
                        r.id(),
                        r.bookingCode(),
                        r.status().name(),
                        r.serviceName(),
                        r.localitySummary(),
                        r.currentWave(),
                        r.reassignmentCount(),
                        r.assignedTechnicianId(),
                        r.assignedTechnicianId() == null
                                ? null
                                : resolveTechnicianName(r.assignedTechnicianId(), names),
                        r.visitFeePaise(),
                        r.createdAt(),
                        r.noTechnicianAt()))
                .toList();
    }

    private String resolveTechnicianName(UUID techId, Map<UUID, String> cache) {
        return cache.computeIfAbsent(techId, id -> technicianLookupService
                .findTechnicianSummary(id)
                .map(TechnicianTrackingSummaryDto::displayName)
                .orElse("Technician"));
    }

    private TechnicianJobDto toTechnicianJobDto(BookingDispatchView view) {
        String navUrl = buildGoogleMapsNavUrl(view);
        return new TechnicianJobDto(
                view.id(),
                view.bookingCode(),
                view.status().name(),
                view.serviceName(),
                view.issueDescription(),
                view.localitySummary(),
                view.fullAddressLine(),
                view.landmark(),
                view.pincode(),
                view.latitude(),
                view.longitude(),
                navUrl,
                view.customerDisplayName(),
                view.customerPhoneE164(),
                view.visitFeePaise(),
                view.visitFeeIsPlaceholder(),
                view.assignedAt(),
                view.enRouteAt(),
                view.arrivedAt(),
                view.createdAt());
    }

    private String buildGoogleMapsNavUrl(BookingDispatchView view) {
        if (view.latitude() != null && view.longitude() != null) {
            return "https://www.google.com/maps/dir/?api=1&destination=" + view.latitude() + "," + view.longitude();
        }
        String query = view.fullAddressLine() != null && !view.fullAddressLine().isBlank()
                ? view.fullAddressLine()
                : view.localitySummary();
        return "https://www.google.com/maps/dir/?api=1&destination="
                + URLEncoder.encode(query != null ? query : "", StandardCharsets.UTF_8);
    }

    static boolean isWithinOperatingHours(DispatchPolicyView policy, Instant evalTime) {
        if (policy == null || policy.operatingStartLocal() == null || policy.operatingEndLocal() == null) {
            return true;
        }
        ZoneId zone = ZoneId.of(policy.timezone() != null ? policy.timezone() : "Asia/Kolkata");
        LocalTime localNow = evalTime.atZone(zone).toLocalTime();
        return !localNow.isBefore(policy.operatingStartLocal()) && !localNow.isAfter(policy.operatingEndLocal());
    }

    public record WorkerSweepResult(int dispatchesStarted, int wavesExpired) {}
}
