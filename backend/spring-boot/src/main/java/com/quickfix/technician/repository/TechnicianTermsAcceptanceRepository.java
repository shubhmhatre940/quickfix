package com.quickfix.technician.repository;

import com.quickfix.technician.domain.TechnicianTermsAcceptanceEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianTermsAcceptanceRepository extends JpaRepository<TechnicianTermsAcceptanceEntity, UUID> {

    List<TechnicianTermsAcceptanceEntity> findByTechnicianIdOrderByAcceptedAtDesc(UUID technicianId);

    Optional<TechnicianTermsAcceptanceEntity> findByTechnicianIdAndAgreementVersion(
            UUID technicianId, String agreementVersion);
}
