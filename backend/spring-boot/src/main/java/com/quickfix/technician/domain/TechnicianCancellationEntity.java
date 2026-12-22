package com.quickfix.technician.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_cancellations")
public class TechnicianCancellationEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "service_request_id", nullable = false, updatable = false)
    private UUID serviceRequestId;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT", updatable = false)
    private String reason;

    @Column(name = "cancelled_at", nullable = false, updatable = false)
    private Instant cancelledAt;

    protected TechnicianCancellationEntity() {}

    public TechnicianCancellationEntity(
            UUID id, UUID technicianId, UUID serviceRequestId, String reason, Instant cancelledAt) {
        this.id = id;
        this.technicianId = technicianId;
        this.serviceRequestId = serviceRequestId;
        this.reason = reason;
        this.cancelledAt = cancelledAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public UUID getServiceRequestId() {
        return serviceRequestId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }
}
