package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianServiceAreaEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianServiceAreaRepository extends JpaRepository<TechnicianServiceAreaEntity, UUID> {

    List<TechnicianServiceAreaEntity> findByTechnicianIdOrderByPriorityAsc(UUID technicianId);

    List<TechnicianServiceAreaEntity> findByTechnicianIdIn(Collection<UUID> technicianIds);
}
