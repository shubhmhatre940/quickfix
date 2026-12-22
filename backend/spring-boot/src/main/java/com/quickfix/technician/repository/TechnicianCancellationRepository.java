package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianCancellationEntity;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianCancellationRepository extends JpaRepository<TechnicianCancellationEntity, UUID> {

    long countByTechnicianIdAndCancelledAtGreaterThanEqual(UUID technicianId, Instant since);
}
