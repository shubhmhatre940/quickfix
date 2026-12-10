package com.quickfix.technician.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_service_areas")
public class TechnicianServiceAreaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "service_area_id", nullable = false, updatable = false)
    private UUID serviceAreaId;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "priority", nullable = false)
    private int priority;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TechnicianServiceAreaEntity() {}

    public TechnicianServiceAreaEntity(UUID id, UUID technicianId, UUID serviceAreaId, int priority, Instant now) {
        this.id = id;
        this.technicianId = technicianId;
        this.serviceAreaId = serviceAreaId;
        this.active = true;
        this.priority = priority;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public UUID getServiceAreaId() {
        return serviceAreaId;
    }

    public boolean isActive() {
        return active;
    }

    public int getPriority() {
        return priority;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void update(boolean active, int priority) {
        this.active = active;
        this.priority = priority;
    }
}
