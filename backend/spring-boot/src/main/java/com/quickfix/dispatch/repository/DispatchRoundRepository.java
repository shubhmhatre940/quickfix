package com.quickfix.dispatch.repository;

import com.quickfix.dispatch.domain.DispatchRoundEntity;
import com.quickfix.dispatch.domain.DispatchRoundStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DispatchRoundRepository extends JpaRepository<DispatchRoundEntity, UUID> {

    List<DispatchRoundEntity> findByServiceRequestIdOrderByRoundNumberDescWaveNumberDesc(UUID serviceRequestId);

    List<DispatchRoundEntity> findByServiceRequestIdAndStatus(UUID serviceRequestId, DispatchRoundStatus status);

    @Query("SELECT COALESCE(MAX(r.roundNumber), 0) FROM DispatchRoundEntity r WHERE r.serviceRequestId = :requestId")
    int findMaxRoundNumber(@Param("requestId") UUID serviceRequestId);

    /**
     * Multi-instance safe claim of expired ACTIVE dispatch rounds using FOR UPDATE SKIP LOCKED.
     */
    @Query(
            value = "SELECT * FROM dispatch_rounds "
                    + "WHERE status = 'ACTIVE' AND expires_at <= :now "
                    + "ORDER BY expires_at ASC "
                    + "LIMIT :limit "
                    + "FOR UPDATE SKIP LOCKED",
            nativeQuery = true)
    List<DispatchRoundEntity> lockExpiredActiveRounds(@Param("now") Instant now, @Param("limit") int limit);
}
