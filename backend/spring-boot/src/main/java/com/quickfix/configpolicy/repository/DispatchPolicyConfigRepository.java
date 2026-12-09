package com.quickfix.configpolicy.repository;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import com.quickfix.configpolicy.domain.DispatchPolicyConfigEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DispatchPolicyConfigRepository extends JpaRepository<DispatchPolicyConfigEntity, UUID> {

    List<DispatchPolicyConfigEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<DispatchPolicyConfigEntity> findByApprovalStatus(OperationalApprovalStatus status);
}
