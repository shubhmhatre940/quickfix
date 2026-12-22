package com.quickfix.dispatch.repository;

import com.quickfix.dispatch.domain.TechnicianOfferEntity;
import com.quickfix.dispatch.domain.TechnicianOfferStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TechnicianOfferRepository extends JpaRepository<TechnicianOfferEntity, UUID> {

    List<TechnicianOfferEntity> findByServiceRequestIdOrderByWaveNumberAscRankPositionAsc(UUID serviceRequestId);

    List<TechnicianOfferEntity> findByDispatchRoundId(UUID dispatchRoundId);

    List<TechnicianOfferEntity> findByServiceRequestIdAndStatus(UUID serviceRequestId, TechnicianOfferStatus status);

    List<TechnicianOfferEntity> findByTechnicianIdAndStatusOrderByExpiresAtAsc(
            UUID technicianId, TechnicianOfferStatus status);

    Optional<TechnicianOfferEntity> findFirstByTechnicianIdAndStatusAndExpiresAtAfterOrderByOfferedAtDesc(
            UUID technicianId, TechnicianOfferStatus status, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM TechnicianOfferEntity o WHERE o.id = :offerId")
    Optional<TechnicianOfferEntity> findByIdForUpdate(@Param("offerId") UUID offerId);

    @Query("SELECT DISTINCT o.technicianId FROM TechnicianOfferEntity o "
            + "WHERE o.serviceRequestId = :requestId "
            + "AND o.status IN ('DECLINED', 'EXPIRED', 'LOST', 'CANCELLED', 'PENDING', 'ACCEPTED')")
    List<UUID> findPreviouslyNotifiedOrExcludedTechnicianIds(@Param("requestId") UUID serviceRequestId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE TechnicianOfferEntity o "
            + "SET o.status = com.quickfix.dispatch.domain.TechnicianOfferStatus.LOST, "
            + "    o.respondedAt = :now "
            + "WHERE o.serviceRequestId = :requestId "
            + "  AND o.id <> :winningOfferId "
            + "  AND o.status = com.quickfix.dispatch.domain.TechnicianOfferStatus.PENDING")
    int markCompetingOffersLost(
            @Param("requestId") UUID serviceRequestId,
            @Param("winningOfferId") UUID winningOfferId,
            @Param("now") Instant now);
}
