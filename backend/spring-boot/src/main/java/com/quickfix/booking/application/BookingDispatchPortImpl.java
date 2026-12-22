package com.quickfix.booking.application;

import com.quickfix.booking.api.BookingDispatchPort;
import com.quickfix.booking.api.BookingDispatchView;
import com.quickfix.booking.api.BookingStatus;
import com.quickfix.booking.domain.CustomerAddressEntity;
import com.quickfix.booking.domain.ServiceRequestEntity;
import com.quickfix.booking.repository.CustomerAddressRepository;
import com.quickfix.booking.repository.ServiceRequestRepository;
import com.quickfix.catalogue.api.CatalogueLookupService;
import com.quickfix.identity.api.CustomerContactDto;
import com.quickfix.identity.api.IdentityAdminSummaryService;
import com.quickfix.shared.error.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingDispatchPortImpl implements BookingDispatchPort {

    private static final List<BookingStatus> ACTIVE_ASSIGNED_JOB_STATUSES =
            List.of(BookingStatus.ASSIGNED, BookingStatus.EN_ROUTE, BookingStatus.ARRIVED);

    private static final List<BookingStatus> OPEN_OPERATIONS_STATUSES = List.of(
            BookingStatus.CREATED,
            BookingStatus.SEARCHING,
            BookingStatus.DISPATCHING,
            BookingStatus.OFFERED,
            BookingStatus.ASSIGNED,
            BookingStatus.EN_ROUTE,
            BookingStatus.ARRIVED,
            BookingStatus.NO_TECHNICIAN,
            BookingStatus.REASSIGNING);

    private final ServiceRequestRepository requestRepository;
    private final CustomerAddressRepository addressRepository;
    private final CatalogueLookupService catalogueLookupService;
    private final IdentityAdminSummaryService identitySummaryService;

    public BookingDispatchPortImpl(
            ServiceRequestRepository requestRepository,
            CustomerAddressRepository addressRepository,
            CatalogueLookupService catalogueLookupService,
            IdentityAdminSummaryService identitySummaryService) {
        this.requestRepository = requestRepository;
        this.addressRepository = addressRepository;
        this.catalogueLookupService = catalogueLookupService;
        this.identitySummaryService = identitySummaryService;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingDispatchView> findRequestView(UUID requestId) {
        if (requestId == null) {
            return Optional.empty();
        }
        return requestRepository.findById(requestId).map(this::toView);
    }

    @Override
    @Transactional
    public List<UUID> lockDueCreatedRequestIdsForDispatch(Instant now, int limit) {
        return requestRepository.lockDueCreatedRequestIdsForDispatch(now, Math.max(1, limit));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveAssignedJob(UUID technicianId) {
        if (technicianId == null) {
            return false;
        }
        return requestRepository.existsByAssignedTechnicianIdAndStatusIn(technicianId, ACTIVE_ASSIGNED_JOB_STATUSES);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingDispatchView> findActiveAssignedJobForTechnician(UUID technicianId) {
        if (technicianId == null) {
            return Optional.empty();
        }
        return requestRepository
                .findFirstByAssignedTechnicianIdAndStatusInOrderByAssignedAtDesc(
                        technicianId, ACTIVE_ASSIGNED_JOB_STATUSES)
                .map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingDispatchView> listJobsForTechnician(UUID technicianId) {
        if (technicianId == null) {
            return List.of();
        }
        return mapViews(requestRepository.findByAssignedTechnicianIdOrderByCreatedAtDesc(technicianId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingDispatchView> listOpenRequestsForOperations() {
        return mapViews(requestRepository.findByStatusInOrderByCreatedAtDesc(OPEN_OPERATIONS_STATUSES));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingDispatchView> listNoTechnicianAlerts() {
        return mapViews(
                requestRepository.findByStatusOrderByNoTechnicianAtDescCreatedAtDesc(BookingStatus.NO_TECHNICIAN));
    }

    @Override
    @Transactional
    public BookingDispatchView transitionToDispatching(
            UUID requestId, UUID dispatchPolicyId, int dispatchPolicyVersion, int wave, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        entity.markDispatching(dispatchPolicyId, dispatchPolicyVersion, wave, now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public BookingDispatchView transitionToOffered(UUID requestId, int wave, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        entity.markOffered(wave, now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public boolean atomicAssignTechnician(UUID requestId, UUID technicianId, Instant now) {
        return requestRepository.atomicAssignTechnician(requestId, technicianId, now) == 1;
    }

    @Override
    @Transactional
    public boolean atomicManualAssignTechnician(UUID requestId, UUID technicianId, Instant now) {
        return requestRepository.atomicManualAssignTechnician(requestId, technicianId, now) == 1;
    }

    @Override
    @Transactional
    public BookingDispatchView markNoTechnician(UUID requestId, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        entity.markNoTechnician(now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public BookingDispatchView markReassigning(
            UUID requestId, UUID cancellingTechnicianId, String reason, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        if (entity.getAssignedTechnicianId() == null
                || !entity.getAssignedTechnicianId().equals(cancellingTechnicianId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "JOB_ACCESS_DENIED",
                    "Only the currently assigned technician may cancel this assignment");
        }
        entity.markReassigning(now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public BookingDispatchView transitionAssignedJobStatus(
            UUID requestId, UUID technicianId, BookingStatus targetStatus, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        if (entity.getAssignedTechnicianId() == null
                || !entity.getAssignedTechnicianId().equals(technicianId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "JOB_ACCESS_DENIED",
                    "Only the assigned technician may update this job's status");
        }
        if (targetStatus == BookingStatus.EN_ROUTE) {
            entity.markEnRoute(now);
        } else if (targetStatus == BookingStatus.ARRIVED) {
            entity.markArrived(now);
        } else {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_BOOKING_TRANSITION",
                    "Phase 5 supports EN_ROUTE and ARRIVED technician job status transitions only");
        }
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public BookingDispatchView retryNoTechnicianBooking(UUID requestId, UUID customerId, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        if (!entity.getCustomerId().equals(customerId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN, "BOOKING_ACCESS_DENIED", "Booking belongs to another customer");
        }
        if (entity.getStatus() != BookingStatus.NO_TECHNICIAN) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BOOKING_NOT_RETRYABLE",
                    "Only NO_TECHNICIAN bookings can be retried (current status: " + entity.getStatus() + ")");
        }
        entity.restartFromNoTechnician(now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional
    public BookingDispatchView adminRetryNoTechnicianBooking(UUID requestId, Instant now) {
        ServiceRequestEntity entity = requireRequest(requestId);
        if (entity.getStatus() != BookingStatus.NO_TECHNICIAN) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "BOOKING_NOT_RETRYABLE",
                    "Only NO_TECHNICIAN bookings can be retried (current status: " + entity.getStatus() + ")");
        }
        entity.restartFromNoTechnician(now);
        requestRepository.saveAndFlush(entity);
        return toView(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BookingDispatchView> findLatestNoTechnicianRequestForCustomer(UUID customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        return requestRepository
                .findFirstByCustomerIdAndStatusInOrderByCreatedAtDesc(customerId, List.of(BookingStatus.NO_TECHNICIAN))
                .map(this::toView);
    }

    private ServiceRequestEntity requireRequest(UUID requestId) {
        return requestRepository
                .findById(requestId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "BOOKING_NOT_FOUND", "Booking request not found"));
    }

    private BookingDispatchView toView(ServiceRequestEntity entity) {
        return mapViews(List.of(entity)).getFirst();
    }

    private List<BookingDispatchView> mapViews(List<ServiceRequestEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<UUID> serviceIds =
                entities.stream().map(ServiceRequestEntity::getServiceId).collect(Collectors.toSet());
        Set<UUID> areaIds = entities.stream()
                .map(ServiceRequestEntity::getServiceAreaId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<UUID> customerIds =
                entities.stream().map(ServiceRequestEntity::getCustomerId).collect(Collectors.toSet());
        Set<UUID> addressIds =
                entities.stream().map(ServiceRequestEntity::getAddressId).collect(Collectors.toSet());

        Map<UUID, String> serviceNames = catalogueLookupService.findServiceEnglishNames(serviceIds);
        Map<UUID, String> areaNames = areaIds.isEmpty() ? Map.of() : catalogueLookupService.findAreaNames(areaIds);
        Map<UUID, CustomerContactDto> customers = identitySummaryService.findCustomerContactsByIds(customerIds);
        Map<UUID, CustomerAddressEntity> addresses = addressRepository.findAllById(addressIds).stream()
                .collect(Collectors.toMap(CustomerAddressEntity::getId, a -> a));

        return entities.stream()
                .map(req -> {
                    CustomerContactDto customer = customers.get(req.getCustomerId());
                    CustomerAddressEntity addr = addresses.get(req.getAddressId());
                    Optional<CustomerAddressRepository.AddressCoordinateProjection> coord =
                            addressRepository.findCoordinateById(req.getAddressId());
                    String areaName =
                            req.getServiceAreaId() != null ? areaNames.getOrDefault(req.getServiceAreaId(), "") : "";
                    String localitySummary = buildLocalitySummary(areaName, addr);
                    return new BookingDispatchView(
                            req.getId(),
                            req.getBookingCode(),
                            req.getCustomerId(),
                            customer != null ? customer.displayName() : null,
                            customer != null ? customer.phoneE164() : null,
                            req.getPreferredLanguage(),
                            req.getCategoryId(),
                            req.getServiceId(),
                            serviceNames.getOrDefault(req.getServiceId(), ""),
                            req.getIssueTypeId(),
                            req.getIssueDescription(),
                            req.getServiceAreaId(),
                            areaName,
                            localitySummary,
                            addr != null ? addr.getAddressLine() : "",
                            addr != null ? addr.getLandmark() : null,
                            addr != null ? addr.getPincode() : null,
                            coord.map(CustomerAddressRepository.AddressCoordinateProjection::getLatitude)
                                    .orElse(null),
                            coord.map(CustomerAddressRepository.AddressCoordinateProjection::getLongitude)
                                    .orElse(null),
                            req.getStatus(),
                            req.getVisitFeePaise(),
                            req.isVisitFeeIsPlaceholder(),
                            req.getScheduledFor(),
                            req.isOutsideOperatingHours(),
                            req.getAssignedTechnicianId(),
                            req.getAssignedAt(),
                            req.getEnRouteAt(),
                            req.getArrivedAt(),
                            req.getDispatchStartedAt(),
                            req.getCurrentWave(),
                            req.getReassignmentCount(),
                            req.getNoTechnicianAt(),
                            req.getCreatedAt());
                })
                .toList();
    }

    private String buildLocalitySummary(String areaName, CustomerAddressEntity address) {
        if (areaName != null && !areaName.isBlank()) {
            if (address != null
                    && address.getPincode() != null
                    && !address.getPincode().isBlank()
                    && !areaName.contains(address.getPincode())) {
                return areaName + " (" + address.getPincode() + ")";
            }
            return areaName;
        }
        if (address != null
                && address.getPincode() != null
                && !address.getPincode().isBlank()) {
            return "Pincode " + address.getPincode();
        }
        return "Service locality";
    }
}
