package com.quickfix.booking.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public booking lifecycle & dispatch persistence port owned by the booking module.
 * Enforces validated state transitions and single-statement conditional atomic assignment.
 */
public interface BookingDispatchPort {

    Optional<BookingDispatchView> findRequestView(UUID requestId);

    List<UUID> lockDueCreatedRequestIdsForDispatch(Instant now, int limit);

    boolean hasActiveAssignedJob(UUID technicianId);

    Optional<BookingDispatchView> findActiveAssignedJobForTechnician(UUID technicianId);

    List<BookingDispatchView> listJobsForTechnician(UUID technicianId);

    List<BookingDispatchView> listOpenRequestsForOperations();

    List<BookingDispatchView> listNoTechnicianAlerts();

    BookingDispatchView transitionToDispatching(
            UUID requestId, UUID dispatchPolicyId, int dispatchPolicyVersion, int wave, Instant now);

    BookingDispatchView transitionToOffered(UUID requestId, int wave, Instant now);

    /**
     * Single conditional SQL UPDATE guaranteeing at most one winner under concurrent acceptance.
     *
     * @return true if this caller won assignment, false if already assigned or no longer eligible
     */
    boolean atomicAssignTechnician(UUID requestId, UUID technicianId, Instant now);

    /**
     * Single conditional SQL UPDATE for admin manual assignment (permits CREATED / NO_TECHNICIAN too).
     */
    boolean atomicManualAssignTechnician(UUID requestId, UUID technicianId, Instant now);

    BookingDispatchView markNoTechnician(UUID requestId, Instant now);

    BookingDispatchView markReassigning(UUID requestId, UUID cancellingTechnicianId, String reason, Instant now);

    BookingDispatchView transitionAssignedJobStatus(
            UUID requestId, UUID technicianId, BookingStatus targetStatus, Instant now);

    BookingDispatchView retryNoTechnicianBooking(UUID requestId, UUID customerId, Instant now);

    BookingDispatchView adminRetryNoTechnicianBooking(UUID requestId, Instant now);

    Optional<BookingDispatchView> findLatestNoTechnicianRequestForCustomer(UUID customerId);
}
