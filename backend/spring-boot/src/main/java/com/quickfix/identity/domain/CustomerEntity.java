package com.quickfix.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customers")
public class CustomerEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "phone_e164", nullable = false, unique = true, length = 20)
    private String phoneE164;

    @Column(name = "display_name", length = 150)
    private String displayName;

    @Column(name = "preferred_language", nullable = false, length = 10)
    private String preferredLanguage;

    @Column(name = "opted_in", nullable = false)
    private boolean optedIn;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CustomerEntity() {}

    public CustomerEntity(
            UUID id, String phoneE164, String displayName, String preferredLanguage, boolean optedIn, Instant now) {
        this.id = id;
        this.phoneE164 = phoneE164;
        this.displayName = displayName;
        this.preferredLanguage = preferredLanguage;
        this.optedIn = optedIn;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getPhoneE164() {
        return phoneE164;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public boolean isOptedIn() {
        return optedIn;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updatePreferredLanguage(String preferredLanguage, Instant now) {
        this.preferredLanguage = preferredLanguage;
        this.updatedAt = now;
    }

    public void updateDisplayNameIfMissing(String candidateName, Instant now) {
        if ((this.displayName == null || this.displayName.isBlank())
                && candidateName != null
                && !candidateName.isBlank()) {
            this.displayName = candidateName
                    .trim()
                    .substring(0, Math.min(candidateName.trim().length(), 150));
            this.updatedAt = now;
        }
    }
}
