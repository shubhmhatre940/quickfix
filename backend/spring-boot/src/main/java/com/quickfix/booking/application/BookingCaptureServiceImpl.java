package com.quickfix.booking.application;

import com.quickfix.audit.api.AuditEventCommand;
import com.quickfix.audit.api.AuditService;
import com.quickfix.booking.api.BookingCaptureService;
import com.quickfix.booking.api.BookingMediaDraftDto;
import com.quickfix.booking.api.BookingPreviewDto;
import com.quickfix.booking.api.BookingRequestDto;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.booking.api.CreateBookingRequestCommand;
import com.quickfix.booking.domain.BookingStateMachine;
import com.quickfix.booking.domain.CustomerAddressEntity;
import com.quickfix.booking.domain.ServiceRequestEntity;
import com.quickfix.booking.domain.ServiceRequestMediaEntity;
import com.quickfix.booking.repository.CustomerAddressRepository;
import com.quickfix.booking.repository.ServiceRequestMediaRepository;
import com.quickfix.booking.repository.ServiceRequestRepository;
import com.quickfix.catalogue.api.AreaOptionDto;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.catalogue.api.ServiceRefDto;
import com.quickfix.configpolicy.api.DispatchPolicyView;
import com.quickfix.configpolicy.api.OperationalPolicyLookupService;
import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.CommercialPolicyResolver;
import com.quickfix.pricing.api.ResolvedCancellationDto;
import com.quickfix.pricing.api.ResolvedCommercialSnapshot;
import com.quickfix.pricing.api.ResolvedCommissionDto;
import com.quickfix.pricing.api.ResolvedVisitFeeDto;
import com.quickfix.shared.error.ApiException;
import com.quickfix.shared.events.BookingCancelledEvent;
import com.quickfix.shared.events.BookingCreatedEvent;
import com.quickfix.shared.storage.PrivateObjectStorage;
import com.quickfix.shared.storage.StoredObjectRef;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingCaptureServiceImpl implements BookingCaptureService {

    private static final String BOOKING_MEDIA_NAMESPACE = "booking-media";
    private static final double DEFAULT_AREA_SEARCH_RADIUS_METERS = 15_000.0;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CustomerAddressRepository addressRepository;
    private final ServiceRequestRepository requestRepository;
    private final ServiceRequestMediaRepository mediaRepository;
    private final CatalogueLookupService catalogueLookupService;
    private final CommercialPolicyResolver commercialPolicyResolver;
    private final OperationalPolicyLookupService operationalPolicyLookupService;
    private final PrivateObjectStorage privateObjectStorage;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    @SuppressWarnings("checkstyle:ParameterNumber")
    public BookingCaptureServiceImpl(
            CustomerAddressRepository addressRepository,
            ServiceRequestRepository requestRepository,
            ServiceRequestMediaRepository mediaRepository,
            CatalogueLookupService catalogueLookupService,
            CommercialPolicyResolver commercialPolicyResolver,
            OperationalPolicyLookupService operationalPolicyLookupService,
            PrivateObjectStorage privateObjectStorage,
            AuditService auditService,
            ApplicationEventPublisher eventPublisher) {
        this.addressRepository = addressRepository;
        this.requestRepository = requestRepository;
        this.mediaRepository = mediaRepository;
        this.catalogueLookupService = catalogueLookupService;
        this.commercialPolicyResolver = commercialPolicyResolver;
        this.operationalPolicyLookupService = operationalPolicyLookupService;
        this.privateObjectStorage = privateObjectStorage;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional(readOnly = true)
    public BookingPreviewDto previewBooking(UUID serviceId, UUID serviceAreaId, Instant atTime) {
        Instant evalTime = atTime != null ? atTime : Instant.now();
        ServiceRefDto service = catalogueLookupService
                .findServiceById(serviceId)
                .filter(ServiceRefDto::active)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "SERVICE_NOT_AVAILABLE", "Selected service is not currently active"));

        ResolvedCommercialSnapshot commercial =
                commercialPolicyResolver.resolve(serviceId, serviceAreaId, null, false, evalTime);
        DispatchPolicyView dispatchPolicy = operationalPolicyLookupService.resolveDispatchPolicy(evalTime);

        String serviceName = catalogueLookupService
                .findServiceEnglishNames(List.of(serviceId))
                .getOrDefault(serviceId, service.slug());
        String areaName = serviceAreaId == null
                ? ""
                : catalogueLookupService.findAreaNames(List.of(serviceAreaId)).getOrDefault(serviceAreaId, "");

        ResolvedVisitFeeDto visitFee = commercial.visitFee();
        ResolvedCancellationDto customerCancel =
                commercial.cancellationPolicies().get(CancellationActorType.CUSTOMER_CANCELLATION);

        long visitFeePaise = visitFee != null && visitFee.enabled() ? visitFee.visitingFeePaise() : 0L;
        boolean adjustable = visitFee != null && visitFee.visitFeeAdjustableInQuote();
        boolean commissionable = visitFee != null && visitFee.commissionable();
        boolean placeholderFee = visitFee == null || visitFee.placeholderFee();

        boolean cancelFeeEnabled = customerCancel != null && customerCancel.feeEnabled();
        String cancelSummary = resolveCancellationSummary(customerCancel);

        OperatingHoursCheck hoursCheck = evaluateOperatingHours(dispatchPolicy, evalTime);

        return new BookingPreviewDto(
                service.serviceId(),
                service.categoryId(),
                serviceAreaId,
                serviceName,
                areaName,
                visitFeePaise,
                adjustable,
                commissionable,
                placeholderFee,
                cancelFeeEnabled,
                cancelSummary,
                hoursCheck.outside(),
                hoursCheck.nextOpeningSlot(),
                hoursCheck.hoursSummary());
    }

    @Override
    @Transactional
    public BookingRequestDto createServiceRequest(CreateBookingRequestCommand command) {
        Instant now = Instant.now();
        ServiceRefDto service = catalogueLookupService
                .findServiceById(command.serviceId())
                .filter(ServiceRefDto::active)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST, "SERVICE_NOT_AVAILABLE", "Selected service is not active"));

        ResolvedCommercialSnapshot commercial =
                commercialPolicyResolver.resolve(command.serviceId(), command.serviceAreaId(), null, false, now);

        UUID addressId = UUID.randomUUID();
        CustomerAddressEntity address = new CustomerAddressEntity(
                addressId,
                command.customerId(),
                command.serviceAreaId(),
                command.locationSource().name(),
                command.addressLine(),
                command.landmark(),
                command.pincode(),
                command.locationSource(),
                now);
        addressRepository.saveAndFlush(address);
        if (command.latitude() != null && command.longitude() != null) {
            addressRepository.updateLocationPoint(addressId, command.longitude(), command.latitude());
        }

        ResolvedVisitFeeDto visitFee = commercial.visitFee();
        ResolvedCommissionDto commission = commercial.commission();
        ResolvedCancellationDto customerCancel =
                commercial.cancellationPolicies().get(CancellationActorType.CUSTOMER_CANCELLATION);

        UUID requestId = UUID.randomUUID();
        String bookingCode = generateBookingCode(now);
        ServiceRequestEntity entity = new ServiceRequestEntity(
                requestId,
                bookingCode,
                command.customerId(),
                addressId,
                command.serviceAreaId(),
                command.categoryId() != null ? command.categoryId() : service.categoryId(),
                service.serviceId(),
                command.issueTypeId(),
                command.issueDescription(),
                command.preferredLanguage() != null ? command.preferredLanguage() : "en",
                command.scheduledFor(),
                command.outsideOperatingHours(),
                now,
                visitFee != null && visitFee.enabled() ? visitFee.visitingFeePaise() : 0L,
                visitFee != null ? visitFee.configId() : null,
                visitFee != null ? visitFee.version() : null,
                visitFee != null && visitFee.visitFeeAdjustableInQuote(),
                visitFee != null && visitFee.commissionable(),
                visitFee == null || visitFee.placeholderFee(),
                commission != null ? commission.ruleId() : null,
                commission != null ? commission.version() : null,
                commission != null ? commission.effectiveRateBps() : 1200,
                customerCancel != null ? customerCancel.policyId() : null,
                customerCancel != null ? customerCancel.version() : null,
                customerCancel != null && customerCancel.feeEnabled(),
                resolveCancellationSummary(customerCancel),
                now);
        requestRepository.saveAndFlush(entity);

        int mediaCount = 0;
        if (command.media() != null) {
            for (BookingMediaDraftDto media : command.media()) {
                mediaRepository.save(new ServiceRequestMediaEntity(
                        UUID.randomUUID(),
                        requestId,
                        media.mediaType(),
                        media.providerMediaId(),
                        media.storageKey(),
                        media.contentType(),
                        media.sizeBytes(),
                        media.sha256Checksum(),
                        now));
                mediaCount++;
            }
        }

        auditService.record(new AuditEventCommand(
                null,
                "CUSTOMER",
                "BOOKING_REQUEST_CREATED",
                "SERVICE_REQUEST",
                requestId.toString(),
                null,
                Map.of(
                        "bookingCode", bookingCode,
                        "serviceId", service.serviceId().toString(),
                        "status", BookingStatus.CREATED.name(),
                        "visitFeePaise", entity.getVisitFeePaise(),
                        "outsideOperatingHours", entity.isOutsideOperatingHours()),
                "Customer confirmed booking request via WhatsApp",
                "whatsapp-webhook",
                null));

        eventPublisher.publishEvent(new BookingCreatedEvent(
                entity.getId(), entity.getBookingCode(), entity.getScheduledFor(), entity.isOutsideOperatingHours()));

        return toDto(entity, mediaCount);
    }

    @Override
    @Transactional
    public BookingRequestDto cancelBeforeAssignment(UUID requestId, UUID customerId, String reason) {
        ServiceRequestEntity entity = requestRepository
                .findById(requestId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking request not found"));
        if (!entity.getCustomerId().equals(customerId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "BOOKING_ACCESS_DENIED", "Booking belongs to another customer");
        }
        if (!BookingStateMachine.canTransition(entity.getStatus(), BookingStatus.CANCELLED)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BOOKING_CANNOT_BE_CANCELLED",
                    "Booking cannot be cancelled in status " + entity.getStatus());
        }

        BookingStatus beforeStatus = entity.getStatus();
        UUID previouslyAssignedTech = entity.getAssignedTechnicianId();
        Instant now = Instant.now();
        String safeReason = (reason == null || reason.isBlank()) ? "Cancelled by customer via WhatsApp" : reason.trim();
        entity.cancel("CUSTOMER", safeReason, 0L, "NOT_APPLICABLE", now);
        requestRepository.save(entity);

        eventPublisher.publishEvent(new BookingCancelledEvent(
                entity.getId(), entity.getBookingCode(), previouslyAssignedTech, "CUSTOMER", safeReason, now));

        auditService.record(new AuditEventCommand(
                null,
                "CUSTOMER",
                "BOOKING_REQUEST_CANCELLED",
                "SERVICE_REQUEST",
                entity.getId().toString(),
                Map.of("status", beforeStatus.name()),
                Map.of("status", BookingStatus.CANCELLED.name(), "assessedFeePaise", 0L),
                safeReason,
                "whatsapp-webhook",
                null));

        int mediaCount = (int) mediaRepository.countByServiceRequestId(entity.getId());
        eventPublisher.publishEvent(new BookingCreatedEvent(
                entity.getId(), entity.getBookingCode(), entity.getScheduledFor(), entity.isOutsideOperatingHours()));

        return toDto(entity, mediaCount);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingRequestDto> findLatestCancellableRequestForCustomer(UUID customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        return requestRepository
                .findFirstByCustomerIdAndStatusInOrderByCreatedAtDesc(
                        customerId,
                        List.of(
                                BookingStatus.CREATED,
                                BookingStatus.SEARCHING,
                                BookingStatus.DISPATCHING,
                                BookingStatus.OFFERED,
                                BookingStatus.ASSIGNED,
                                BookingStatus.EN_ROUTE,
                                BookingStatus.NO_TECHNICIAN,
                                BookingStatus.REASSIGNING))
                .map(req -> toDto(req, (int) mediaRepository.countByServiceRequestId(req.getId())));
    }

    @Override
    public BookingMediaDraftDto storeCustomerMedia(
            String mediaType, String providerMediaId, String contentType, byte[] content) {
        String normalizedMediaType = "VIDEO".equalsIgnoreCase(mediaType) ? "VIDEO" : "IMAGE";
        StoredObjectRef ref = privateObjectStorage.store(BOOKING_MEDIA_NAMESPACE, contentType, content);
        return new BookingMediaDraftDto(
                normalizedMediaType,
                providerMediaId,
                ref.storageKey(),
                contentType.toLowerCase(Locale.ROOT),
                ref.sizeBytes(),
                ref.sha256Checksum());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> resolveMatchingServiceArea(Double latitude, Double longitude, String addressText) {
        if (latitude != null && longitude != null) {
            Optional<AreaOptionDto> nearest = catalogueLookupService.findNearestActiveArea(
                    latitude, longitude, DEFAULT_AREA_SEARCH_RADIUS_METERS);
            if (nearest.isPresent()) {
                return Optional.of(nearest.get().areaId());
            }
        }
        List<AreaOptionDto> activeAreas = catalogueLookupService.listActiveAreas();
        if (addressText != null && !addressText.isBlank()) {
            String lower = addressText.toLowerCase(Locale.ROOT);
            for (AreaOptionDto area : activeAreas) {
                if (area.pincode() != null && !area.pincode().isBlank() && lower.contains(area.pincode())) {
                    return Optional.of(area.areaId());
                }
                if (area.name() != null && !area.name().isBlank()) {
                    String firstToken = area.name().split(",")[0].trim().toLowerCase(Locale.ROOT);
                    if (!firstToken.isBlank() && lower.contains(firstToken)) {
                        return Optional.of(area.areaId());
                    }
                }
            }
        }
        return activeAreas.size() == 1 ? Optional.of(activeAreas.get(0).areaId()) : Optional.empty();
    }

    private BookingRequestDto toDto(ServiceRequestEntity entity, int mediaCount) {
        String serviceName = catalogueLookupService
                .findServiceEnglishNames(List.of(entity.getServiceId()))
                .getOrDefault(entity.getServiceId(), "");
        String areaName = entity.getServiceAreaId() == null
                ? ""
                : catalogueLookupService
                        .findAreaNames(List.of(entity.getServiceAreaId()))
                        .getOrDefault(entity.getServiceAreaId(), "");
        return new BookingRequestDto(
                entity.getId(),
                entity.getBookingCode(),
                entity.getCustomerId(),
                entity.getServiceId(),
                serviceName,
                areaName,
                entity.getStatus(),
                entity.getVisitFeePaise(),
                entity.isVisitFeeIsPlaceholder(),
                entity.isCancellationFeeEnabled(),
                entity.getCancellationFeeSummary(),
                entity.getScheduledFor(),
                entity.isOutsideOperatingHours(),
                mediaCount,
                entity.getCreatedAt(),
                entity.getCancelledAt());
    }

    private String resolveCancellationSummary(ResolvedCancellationDto customerCancel) {
        if (customerCancel == null || !customerCancel.feeEnabled()) {
            return "Free cancellation before technician assignment (cancellation fees are currently disabled).";
        }
        if (customerCancel.notificationText() != null
                && !customerCancel.notificationText().isBlank()) {
            return customerCancel.notificationText();
        }
        return "Cancellation policy version v" + customerCancel.version() + " applies.";
    }

    private OperatingHoursCheck evaluateOperatingHours(DispatchPolicyView policy, Instant evalTime) {
        if (policy == null || policy.operatingStartLocal() == null || policy.operatingEndLocal() == null) {
            return new OperatingHoursCheck(false, null, "09:00-21:00 IST");
        }
        ZoneId zone = ZoneId.of(policy.timezone() != null ? policy.timezone() : "Asia/Kolkata");
        ZonedDateTime localNow = evalTime.atZone(zone);
        LocalTime nowTime = localNow.toLocalTime();
        LocalTime start = policy.operatingStartLocal();
        LocalTime end = policy.operatingEndLocal();
        String summary = TIME_FMT.format(start) + "-" + TIME_FMT.format(end) + " " + zone.getId();

        boolean withinHours = !nowTime.isBefore(start) && !nowTime.isAfter(end);
        if (withinHours) {
            return new OperatingHoursCheck(false, null, summary);
        }
        LocalDate nextDate = nowTime.isBefore(start)
                ? localNow.toLocalDate()
                : localNow.toLocalDate().plusDays(1);
        Instant nextOpening = ZonedDateTime.of(nextDate, start, zone).toInstant();
        return new OperatingHoursCheck(true, nextOpening, summary);
    }

    private String generateBookingCode(Instant now) {
        int year = now.atZone(ZoneId.of("Asia/Kolkata")).getYear();
        int suffix = 100000 + RANDOM.nextInt(900000);
        return "QF-" + year + "-" + suffix;
    }

    private record OperatingHoursCheck(boolean outside, Instant nextOpeningSlot, String hoursSummary) {}
}
