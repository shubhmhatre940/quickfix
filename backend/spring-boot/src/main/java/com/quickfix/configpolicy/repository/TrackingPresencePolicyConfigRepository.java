package com.quickfix.configpolicy.repository;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import com.quickfix.configpolicy.domain.TrackingPresencePolicyConfigEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackingPresencePolicyConfigRepository
        extends JpaRepository<TrackingPresencePolicyConfigEntity, UUID> {

    List<TrackingPresencePolicyConfigEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<TrackingPresencePolicyConfigEntity> findByApprovalStatus(OperationalApprovalStatus status);
}
