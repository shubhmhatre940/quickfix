package com.quickfix.configpolicy.repository;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import com.quickfix.configpolicy.domain.WarrantyPolicyConfigEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarrantyPolicyConfigRepository extends JpaRepository<WarrantyPolicyConfigEntity, UUID> {

    List<WarrantyPolicyConfigEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<WarrantyPolicyConfigEntity> findByServiceIdOrderByVersionDesc(UUID serviceId);

    List<WarrantyPolicyConfigEntity> findByServiceIdIsNullOrderByVersionDesc();

    List<WarrantyPolicyConfigEntity> findByApprovalStatus(OperationalApprovalStatus status);
}
