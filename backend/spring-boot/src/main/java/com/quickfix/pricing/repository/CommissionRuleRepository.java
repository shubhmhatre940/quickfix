package com.quickfix.pricing.repository;

import com.quickfix.pricing.api.CommissionScopeType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.domain.CommissionRuleEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommissionRuleRepository extends JpaRepository<CommissionRuleEntity, UUID> {

    List<CommissionRuleEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<CommissionRuleEntity> findByScopeTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(
            CommissionScopeType scopeType);

    List<CommissionRuleEntity> findByApprovalStatus(PolicyApprovalStatus approvalStatus);

    List<CommissionRuleEntity> findByScopeTypeAndApprovalStatusOrderByEffectiveFromDescVersionDesc(
            CommissionScopeType scopeType, PolicyApprovalStatus approvalStatus);
}
