package com.quickfix.booking.repository;

import com.quickfix.booking.api.BookingStatus;
import com.quickfix.booking.domain.ServiceRequestEntity;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequestEntity, UUID> {

    Optional<ServiceRequestEntity> findByBookingCode(String bookingCode);

    Optional<ServiceRequestEntity> findFirstByCustomerIdAndStatusInOrderByCreatedAtDesc(
            UUID customerId, Collection<BookingStatus> statuses);
}
