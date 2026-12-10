package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianSkillEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianSkillRepository extends JpaRepository<TechnicianSkillEntity, UUID> {

    List<TechnicianSkillEntity> findByTechnicianIdOrderByCreatedAtAsc(UUID technicianId);

    List<TechnicianSkillEntity> findByTechnicianIdIn(Collection<UUID> technicianIds);

    Optional<TechnicianSkillEntity> findByTechnicianIdAndServiceId(UUID technicianId, UUID serviceId);
}
