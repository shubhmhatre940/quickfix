package com.quickfix.booking.repository;

import com.quickfix.booking.api.BookingStatus;
import com.quickfix.booking.domain.ServiceRequestEntity;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequestEntity, UUID> {

    Optional<ServiceRequestEntity> findByBookingCode(String bookingCode);

    Optional<ServiceRequestEntity> findFirstByCustomerIdAndStatusInOrderByCreatedAtDesc(
            UUID customerId, Collection<BookingStatus> statuses);

    boolean existsByAssignedTechnicianIdAndStatusIn(UUID technicianId, Collection<BookingStatus> statuses);

    Optional<ServiceRequestEntity> findFirstByAssignedTechnicianIdAndStatusInOrderByAssignedAtDesc(
            UUID technicianId, Collection<BookingStatus> statuses);

    List<ServiceRequestEntity> findByAssignedTechnicianIdOrderByCreatedAtDesc(UUID technicianId);

    List<ServiceRequestEntity> findByStatusInOrderByCreatedAtDesc(Collection<BookingStatus> statuses);

    List<ServiceRequestEntity> findByStatusOrderByNoTechnicianAtDescCreatedAtDesc(BookingStatus status);

    @Query(
            value = "SELECT id FROM service_requests "
                    + "WHERE status = 'CREATED' "
                    + "  AND (scheduled_for IS NULL OR scheduled_for <= :now) "
                    + "ORDER BY created_at ASC "
                    + "LIMIT :limit "
                    + "FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    List<UUID> lockDueCreatedRequestIdsForDispatch(@Param("now") Instant now, @Param("limit") int limit);

    /**
     * Single conditional SQL UPDATE enforcing Plan V2.0 Section 6.4 atomic first-valid acceptance.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "UPDATE service_requests "
                    + "SET status = 'ASSIGNED', "
                    + "    assigned_technician_id = :technicianId, "
                    + "    assigned_at = :now, "
                    + "    no_technician_at = NULL, "
                    + "    updated_at = :now "
                    + "WHERE id = :requestId "
                    + "  AND status IN ('DISPATCHING', 'OFFERED', 'REASSIGNING', 'SEARCHING') "
                    + "  AND assigned_technician_id IS NULL",
            nativeQuery = true)
    int atomicAssignTechnician(
            @Param("requestId") UUID requestId, @Param("technicianId") UUID technicianId, @Param("now") Instant now);

    /**
     * Single conditional SQL UPDATE for audited admin manual assignment.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "UPDATE service_requests "
                    + "SET status = 'ASSIGNED', "
                    + "    assigned_technician_id = :technicianId, "
                    + "    assigned_at = :now, "
                    + "    no_technician_at = NULL, "
                    + "    updated_at = :now "
                    + "WHERE id = :requestId "
                    + "  AND status IN ('CREATED', 'DISPATCHING', 'OFFERED',"
                    + " 'REASSIGNING', 'NO_TECHNICIAN', 'SEARCHING') "
                    + "  AND assigned_technician_id IS NULL",
            nativeQuery = true)
    int atomicManualAssignTechnician(
            @Param("requestId") UUID requestId, @Param("technicianId") UUID technicianId, @Param("now") Instant now);
}
