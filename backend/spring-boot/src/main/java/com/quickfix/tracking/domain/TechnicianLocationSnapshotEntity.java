package com.quickfix.tracking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_location_snapshots")
public class TechnicianLocationSnapshotEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "session_id", updatable = false)
    private UUID sessionId;

    @Column(name = "accuracy_m", updatable = false)
    private Float accuracyM;

    @Column(name = "source", nullable = false, length = 30, updatable = false)
    private String source;

    @Column(name = "location_mode", nullable = false, length = 20, updatable = false)
    private String locationMode;

    @Column(name = "request_context_id", updatable = false)
    private UUID requestContextId;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    @Column(name = "ingested_at", nullable = false, updatable = false)
    private Instant ingestedAt;

    protected TechnicianLocationSnapshotEntity() {}

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public Float getAccuracyM() {
        return accuracyM;
    }

    public String getSource() {
        return source;
    }

    public String getLocationMode() {
        return locationMode;
    }

    public UUID getRequestContextId() {
        return requestContextId;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }

    public Instant getIngestedAt() {
        return ingestedAt;
    }
}
