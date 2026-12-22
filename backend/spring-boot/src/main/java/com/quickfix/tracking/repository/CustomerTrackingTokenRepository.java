package com.quickfix.tracking.repository;

import com.quickfix.tracking.domain.CustomerTrackingTokenEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerTrackingTokenRepository extends JpaRepository<CustomerTrackingTokenEntity, UUID> {

    Optional<CustomerTrackingTokenEntity> findByTokenHash(String tokenHash);

    List<CustomerTrackingTokenEntity> findByServiceRequestIdAndRevokedAtIsNull(UUID serviceRequestId);
}
