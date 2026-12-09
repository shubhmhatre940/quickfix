package com.quickfix.pricing.repository;

import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.domain.ServiceFeeConfigEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceFeeConfigRepository extends JpaRepository<ServiceFeeConfigEntity, UUID> {

    List<ServiceFeeConfigEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<ServiceFeeConfigEntity> findByServiceIdOrderByEffectiveFromDescVersionDescCreatedAtDesc(UUID serviceId);

    List<ServiceFeeConfigEntity> findByServiceIdAndAreaIdOrderByVersionDesc(UUID serviceId, UUID areaId);

    List<ServiceFeeConfigEntity> findByServiceIdAndAreaIdIsNullOrderByVersionDesc(UUID serviceId);

    List<ServiceFeeConfigEntity> findByServiceIdAndApprovalStatus(UUID serviceId, PolicyApprovalStatus status);
}
