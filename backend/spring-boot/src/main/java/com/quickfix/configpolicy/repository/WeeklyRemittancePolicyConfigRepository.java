package com.quickfix.configpolicy.repository;

import com.quickfix.configpolicy.api.OperationalApprovalStatus;
import com.quickfix.configpolicy.domain.WeeklyRemittancePolicyConfigEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklyRemittancePolicyConfigRepository
        extends JpaRepository<WeeklyRemittancePolicyConfigEntity, UUID> {

    List<WeeklyRemittancePolicyConfigEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<WeeklyRemittancePolicyConfigEntity> findByApprovalStatus(OperationalApprovalStatus status);
}
