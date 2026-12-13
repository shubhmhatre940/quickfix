package com.quickfix.booking.repository;

import com.quickfix.booking.domain.ServiceRequestMediaEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceRequestMediaRepository extends JpaRepository<ServiceRequestMediaEntity, UUID> {

    List<ServiceRequestMediaEntity> findByServiceRequestIdOrderByCreatedAtAsc(UUID serviceRequestId);

    long countByServiceRequestId(UUID serviceRequestId);
}
