package com.quickfix.pricing.repository;

import com.quickfix.pricing.api.CancellationActorType;
import com.quickfix.pricing.api.PolicyApprovalStatus;
import com.quickfix.pricing.domain.CancellationPolicyEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CancellationPolicyRepository extends JpaRepository<CancellationPolicyEntity, UUID> {

    List<CancellationPolicyEntity> findAllByOrderByEffectiveFromDescVersionDescCreatedAtDesc();

    List<CancellationPolicyEntity> findByActorTypeOrderByEffectiveFromDescVersionDescCreatedAtDesc(
            CancellationActorType actorType);

    List<CancellationPolicyEntity> findByApprovalStatus(PolicyApprovalStatus approvalStatus);
}
