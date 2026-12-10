package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianDocumentEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianDocumentRepository extends JpaRepository<TechnicianDocumentEntity, UUID> {

    List<TechnicianDocumentEntity> findByTechnicianIdOrderByUploadedAtDesc(UUID technicianId);

    List<TechnicianDocumentEntity> findByTechnicianIdIn(Collection<UUID> technicianIds);

    Optional<TechnicianDocumentEntity> findByIdAndTechnicianId(UUID id, UUID technicianId);
}
