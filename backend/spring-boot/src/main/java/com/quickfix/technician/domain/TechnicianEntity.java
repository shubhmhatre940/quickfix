package com.quickfix.technician.domain;

import com.quickfix.technician.api.TechnicianVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "technicians")
public class TechnicianEntity {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private TechnicianVerificationStatus verificationStatus;

    @Column(name = "active_status", nullable = false)
    private boolean activeStatus;

    @Column(name = "experience_years", nullable = false)
    private int experienceYears;

    @Column(name = "bio")
    private String bio;

    @Column(name = "preferred_language", nullable = false, length = 10)
    private String preferredLanguage;

    @Column(name = "spoken_languages", nullable = false, length = 60)
    private String spokenLanguages;

    @Column(name = "emergency_contact_name", length = 120)
    private String emergencyContactName;

    @Column(name = "emergency_contact_phone", length = 20)
    private String emergencyContactPhone;

    @Column(name = "agreement_version", length = 60)
    private String agreementVersion;

    @Column(name = "agreement_accepted_at")
    private Instant agreementAcceptedAt;

    @Column(name = "verification_reason")
    private String verificationReason;

    @Column(name = "verified_by")
    private UUID verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "completed_jobs_count", nullable = false)
    private int completedJobsCount;

    @Column(name = "cancelled_jobs_count", nullable = false)
    private int cancelledJobsCount;

    @Column(name = "rating_avg_x100", nullable = false)
    private int ratingAvgX100;

    @Column(name = "last_offered_at")
    private Instant lastOfferedAt;

    @Column(name = "last_assigned_at")
    private Instant lastAssignedAt;

    @Column(name = "reliability_review_required", nullable = false)
    private boolean reliabilityReviewRequired;

    @Column(name = "reliability_review_flagged_at")
    private Instant reliabilityReviewFlaggedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TechnicianEntity() {}

    public TechnicianEntity(UUID userId, Instant now) {
        this.userId = userId;
        this.verificationStatus = TechnicianVerificationStatus.PENDING;
        this.activeStatus = false;
        this.experienceYears = 0;
        this.preferredLanguage = "en";
        this.spokenLanguages = "en";
        this.completedJobsCount = 0;
        this.cancelledJobsCount = 0;
        this.ratingAvgX100 = 500;
        this.reliabilityReviewRequired = false;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return userId;
    }

    public TechnicianVerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public boolean isActiveStatus() {
        return activeStatus;
    }

    public int getExperienceYears() {
        return experienceYears;
    }

    public String getBio() {
        return bio;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public String getSpokenLanguages() {
        return spokenLanguages;
    }

    public String getEmergencyContactName() {
        return emergencyContactName;
    }

    public String getEmergencyContactPhone() {
        return emergencyContactPhone;
    }

    public String getAgreementVersion() {
        return agreementVersion;
    }

    public Instant getAgreementAcceptedAt() {
        return agreementAcceptedAt;
    }

    public String getVerificationReason() {
        return verificationReason;
    }

    public UUID getVerifiedBy() {
        return verifiedBy;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public int getCompletedJobsCount() {
        return completedJobsCount;
    }

    public int getCancelledJobsCount() {
        return cancelledJobsCount;
    }

    public int getRatingAvgX100() {
        return ratingAvgX100;
    }

    public Instant getLastOfferedAt() {
        return lastOfferedAt;
    }

    public Instant getLastAssignedAt() {
        return lastAssignedAt;
    }

    public boolean isReliabilityReviewRequired() {
        return reliabilityReviewRequired;
    }

    public Instant getReliabilityReviewFlaggedAt() {
        return reliabilityReviewFlaggedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateProfile(
            int experienceYears,
            String bio,
            String preferredLanguage,
            String spokenLanguages,
            String emergencyContactName,
            String emergencyContactPhone,
            Instant now) {
        this.experienceYears = experienceYears;
        this.bio = bio;
        this.preferredLanguage = preferredLanguage;
        this.spokenLanguages = spokenLanguages;
        this.emergencyContactName = emergencyContactName;
        this.emergencyContactPhone = emergencyContactPhone;
        this.updatedAt = now;
    }

    public void recordAgreementAccepted(String version, Instant now) {
        this.agreementVersion = version;
        this.agreementAcceptedAt = now;
        this.updatedAt = now;
    }

    public void updateVerification(
            TechnicianVerificationStatus status, boolean active, String reason, UUID adminUserId, Instant now) {
        this.verificationStatus = status;
        this.activeStatus = status == TechnicianVerificationStatus.APPROVED && active;
        this.verificationReason = reason;
        this.verifiedBy = adminUserId;
        this.verifiedAt = now;
        this.updatedAt = now;
    }

    public void recordOfferSent(Instant now) {
        this.lastOfferedAt = now;
        this.updatedAt = now;
    }

    public void recordAssignmentWon(Instant now) {
        this.lastAssignedAt = now;
        this.updatedAt = now;
    }

    public void recordPostAcceptanceCancellation(boolean openAdminReview, Instant now) {
        this.cancelledJobsCount++;
        if (openAdminReview && !this.reliabilityReviewRequired) {
            this.reliabilityReviewRequired = true;
            this.reliabilityReviewFlaggedAt = now;
        }
        this.updatedAt = now;
    }
}
