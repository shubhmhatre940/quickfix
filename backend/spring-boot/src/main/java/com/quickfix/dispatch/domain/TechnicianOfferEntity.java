package com.quickfix.dispatch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_offers")
public class TechnicianOfferEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "dispatch_round_id", nullable = false, updatable = false)
    private UUID dispatchRoundId;

    @Column(name = "service_request_id", nullable = false, updatable = false)
    private UUID serviceRequestId;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "wave_number", nullable = false, updatable = false)
    private int waveNumber;

    @Column(name = "rank_position", nullable = false, updatable = false)
    private int rankPosition;

    @Column(name = "distance_meters")
    private Integer distanceMeters;

    @Column(name = "used_live_gps", nullable = false)
    private boolean usedLiveGps;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private TechnicianOfferStatus status;

    @Column(name = "offered_at", nullable = false, updatable = false)
    private Instant offeredAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "response_channel", length = 30)
    private String responseChannel;

    @Column(name = "decline_reason", columnDefinition = "TEXT")
    private String declineReason;

    protected TechnicianOfferEntity() {}

    @SuppressWarnings("checkstyle:ParameterNumber")
    public TechnicianOfferEntity(
            UUID id,
            UUID dispatchRoundId,
            UUID serviceRequestId,
            UUID technicianId,
            int waveNumber,
            int rankPosition,
            Integer distanceMeters,
            boolean usedLiveGps,
            Instant offeredAt,
            Instant expiresAt) {
        this.id = id;
        this.dispatchRoundId = dispatchRoundId;
        this.serviceRequestId = serviceRequestId;
        this.technicianId = technicianId;
        this.waveNumber = waveNumber;
        this.rankPosition = rankPosition;
        this.distanceMeters = distanceMeters;
        this.usedLiveGps = usedLiveGps;
        this.status = TechnicianOfferStatus.PENDING;
        this.offeredAt = offeredAt;
        this.expiresAt = expiresAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDispatchRoundId() {
        return dispatchRoundId;
    }

    public UUID getServiceRequestId() {
        return serviceRequestId;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public int getWaveNumber() {
        return waveNumber;
    }

    public int getRankPosition() {
        return rankPosition;
    }

    public Integer getDistanceMeters() {
        return distanceMeters;
    }

    public boolean isUsedLiveGps() {
        return usedLiveGps;
    }

    public TechnicianOfferStatus getStatus() {
        return status;
    }

    public Instant getOfferedAt() {
        return offeredAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }

    public String getResponseChannel() {
        return responseChannel;
    }

    public String getDeclineReason() {
        return declineReason;
    }

    public boolean isExpiredAt(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void markAccepted(String channel, Instant now) {
        this.status = TechnicianOfferStatus.ACCEPTED;
        this.responseChannel = channel;
        this.respondedAt = now;
    }

    public void markDeclined(String channel, String reason, Instant now) {
        this.status = TechnicianOfferStatus.DECLINED;
        this.responseChannel = channel;
        this.declineReason = reason;
        this.respondedAt = now;
    }

    public void markExpired(Instant now) {
        this.status = TechnicianOfferStatus.EXPIRED;
        this.responseChannel = "SYSTEM";
        this.respondedAt = now;
    }

    public void markLost(Instant now) {
        this.status = TechnicianOfferStatus.LOST;
        this.responseChannel = "SYSTEM";
        this.respondedAt = now;
    }

    public void markCancelled(String channel, String reason, Instant now) {
        this.status = TechnicianOfferStatus.CANCELLED;
        this.responseChannel = channel;
        this.declineReason = reason;
        this.respondedAt = now;
    }
}
