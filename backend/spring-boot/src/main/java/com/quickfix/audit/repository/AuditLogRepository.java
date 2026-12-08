package com.quickfix.audit.repository;

import com.quickfix.audit.domain.AuditLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {

    List<AuditLogEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
