package com.quickfix.technician.repository;

import com.quickfix.technician.api.TechnicianVerificationStatus;
import com.quickfix.technician.domain.TechnicianEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianRepository extends JpaRepository<TechnicianEntity, UUID> {

    List<TechnicianEntity> findAllByOrderByCreatedAtDesc();

    List<TechnicianEntity> findByVerificationStatusOrderByCreatedAtDesc(TechnicianVerificationStatus status);
}
