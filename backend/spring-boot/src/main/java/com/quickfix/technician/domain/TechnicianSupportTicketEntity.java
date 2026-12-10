package com.quickfix.technician.domain;

import com.quickfix.technician.api.SupportTicketCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_support_tickets")
public class TechnicianSupportTicketEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 40, updatable = false)
    private SupportTicketCategory category;

    @Column(name = "description", nullable = false, updatable = false)
    private String description;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TechnicianSupportTicketEntity() {}

    public TechnicianSupportTicketEntity(
            UUID id, UUID technicianId, SupportTicketCategory category, String description, Instant createdAt) {
        this.id = id;
        this.technicianId = technicianId;
        this.category = category;
        this.description = description;
        this.status = "OPEN";
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public SupportTicketCategory getCategory() {
        return category;
    }

    public String getDescription() {
        return description;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
