package com.quickfix.technician.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technician_terms_acceptances")
public class TechnicianTermsAcceptanceEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "technician_id", nullable = false, updatable = false)
    private UUID technicianId;

    @Column(name = "agreement_version", nullable = false, length = 60, updatable = false)
    private String agreementVersion;

    @Column(name = "is_placeholder_agreement", nullable = false, updatable = false)
    private boolean placeholderAgreement;

    @Column(name = "accepted_at", nullable = false, updatable = false)
    private Instant acceptedAt;

    @Column(name = "source_ip", length = 64, updatable = false)
    private String sourceIp;

    @Column(name = "user_agent", length = 255, updatable = false)
    private String userAgent;

    protected TechnicianTermsAcceptanceEntity() {}

    public TechnicianTermsAcceptanceEntity(
            UUID id,
            UUID technicianId,
            String agreementVersion,
            boolean placeholderAgreement,
            Instant acceptedAt,
            String sourceIp,
            String userAgent) {
        this.id = id;
        this.technicianId = technicianId;
        this.agreementVersion = agreementVersion;
        this.placeholderAgreement = placeholderAgreement;
        this.acceptedAt = acceptedAt;
        this.sourceIp = sourceIp;
        this.userAgent = userAgent;
    }

    public UUID getId() {
        return id;
    }

    public UUID getTechnicianId() {
        return technicianId;
    }

    public String getAgreementVersion() {
        return agreementVersion;
    }

    public boolean isPlaceholderAgreement() {
        return placeholderAgreement;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public String getSourceIp() {
        return sourceIp;
    }

    public String getUserAgent() {
        return userAgent;
    }
}
