package com.quickfix.booking.domain;

import com.quickfix.booking.api.BookingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "service_requests")
public class ServiceRequestEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "booking_code", nullable = false, unique = true, length = 32)
    private String bookingCode;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "address_id", nullable = false)
    private UUID addressId;

    @Column(name = "service_area_id")
    private UUID serviceAreaId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "issue_type_id")
    private UUID issueTypeId;

    @Column(name = "issue_description", nullable = false, columnDefinition = "TEXT")
    private String issueDescription;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private BookingStatus status;

    @Column(name = "preferred_language", nullable = false, length = 10)
    private String preferredLanguage;

    @Column(name = "scheduled_for")
    private Instant scheduledFor;

    @Column(name = "outside_operating_hours", nullable = false)
    private boolean outsideOperatingHours;

    @Column(name = "customer_consent_at", nullable = false)
    private Instant customerConsentAt;

    @Column(name = "visit_fee_paise", nullable = false)
    private long visitFeePaise;

    @Column(name = "visit_fee_config_id")
    private UUID visitFeeConfigId;

    @Column(name = "visit_fee_config_version")
    private Integer visitFeeConfigVersion;

    @Column(name = "visit_fee_adjustable_in_quote", nullable = false)
    private boolean visitFeeAdjustableInQuote;

    @Column(name = "visit_fee_commissionable", nullable = false)
    private boolean visitFeeCommissionable;

    @Column(name = "visit_fee_is_placeholder", nullable = false)
    private boolean visitFeeIsPlaceholder;

    @Column(name = "commission_rule_id")
    private UUID commissionRuleId;

    @Column(name = "commission_rule_version")
    private Integer commissionRuleVersion;

    @Column(name = "commission_rate_bps", nullable = false)
    private int commissionRateBps;

    @Column(name = "customer_cancellation_policy_id")
    private UUID customerCancellationPolicyId;

    @Column(name = "customer_cancellation_policy_version")
    private Integer customerCancellationPolicyVersion;

    @Column(name = "cancellation_fee_enabled", nullable = false)
    private boolean cancellationFeeEnabled;

    @Column(name = "cancellation_fee_summary", columnDefinition = "TEXT")
    private String cancellationFeeSummary;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancelled_by", length = 30)
    private String cancelledBy;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "assessed_cancellation_fee_paise", nullable = false)
    private long assessedCancellationFeePaise;

    @Column(name = "cancellation_fee_collection_status", length = 30)
    private String cancellationFeeCollectionStatus;

    @Column(name = "assigned_technician_id")
    private UUID assignedTechnicianId;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "en_route_at")
    private Instant enRouteAt;

    @Column(name = "arrived_at")
    private Instant arrivedAt;

    @Column(name = "dispatch_started_at")
    private Instant dispatchStartedAt;

    @Column(name = "current_wave", nullable = false)
    private int currentWave;

    @Column(name = "reassignment_count", nullable = false)
    private int reassignmentCount;

    @Column(name = "no_technician_at")
    private Instant noTechnicianAt;

    @Column(name = "dispatch_policy_id")
    private UUID dispatchPolicyId;

    @Column(name = "dispatch_policy_version")
    private Integer dispatchPolicyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ServiceRequestEntity() {}

    @SuppressWarnings("checkstyle:ParameterNumber")
    public ServiceRequestEntity(
            UUID id,
            String bookingCode,
            UUID customerId,
            UUID addressId,
            UUID serviceAreaId,
            UUID categoryId,
            UUID serviceId,
            UUID issueTypeId,
            String issueDescription,
            String preferredLanguage,
            Instant scheduledFor,
            boolean outsideOperatingHours,
            Instant customerConsentAt,
            long visitFeePaise,
            UUID visitFeeConfigId,
            Integer visitFeeConfigVersion,
            boolean visitFeeAdjustableInQuote,
            boolean visitFeeCommissionable,
            boolean visitFeeIsPlaceholder,
            UUID commissionRuleId,
            Integer commissionRuleVersion,
            int commissionRateBps,
            UUID customerCancellationPolicyId,
            Integer customerCancellationPolicyVersion,
            boolean cancellationFeeEnabled,
            String cancellationFeeSummary,
            Instant now) {
        this.id = id;
        this.bookingCode = bookingCode;
        this.customerId = customerId;
        this.addressId = addressId;
        this.serviceAreaId = serviceAreaId;
        this.categoryId = categoryId;
        this.serviceId = serviceId;
        this.issueTypeId = issueTypeId;
        this.issueDescription = issueDescription;
        this.status = BookingStatus.CREATED;
        this.preferredLanguage = preferredLanguage;
        this.scheduledFor = scheduledFor;
        this.outsideOperatingHours = outsideOperatingHours;
        this.customerConsentAt = customerConsentAt;
        this.visitFeePaise = visitFeePaise;
        this.visitFeeConfigId = visitFeeConfigId;
        this.visitFeeConfigVersion = visitFeeConfigVersion;
        this.visitFeeAdjustableInQuote = visitFeeAdjustableInQuote;
        this.visitFeeCommissionable = visitFeeCommissionable;
        this.visitFeeIsPlaceholder = visitFeeIsPlaceholder;
        this.commissionRuleId = commissionRuleId;
        this.commissionRuleVersion = commissionRuleVersion;
        this.commissionRateBps = commissionRateBps;
        this.customerCancellationPolicyId = customerCancellationPolicyId;
        this.customerCancellationPolicyVersion = customerCancellationPolicyVersion;
        this.cancellationFeeEnabled = cancellationFeeEnabled;
        this.cancellationFeeSummary = cancellationFeeSummary;
        this.assessedCancellationFeePaise = 0L;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void cancel(String actor, String reason, long assessedFeePaise, String collectionStatus, Instant now) {
        this.status = BookingStatus.CANCELLED;
        this.cancelledBy = actor;
        this.cancellationReason = reason;
        this.assessedCancellationFeePaise = assessedFeePaise;
        this.cancellationFeeCollectionStatus = collectionStatus;
        this.cancelledAt = now;
        this.updatedAt = now;
    }

    public void markDispatching(UUID policyId, int policyVersion, int wave, Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.DISPATCHING);
        this.status = BookingStatus.DISPATCHING;
        if (this.dispatchStartedAt == null) {
            this.dispatchStartedAt = now;
        }
        this.dispatchPolicyId = policyId;
        this.dispatchPolicyVersion = policyVersion;
        this.currentWave = wave;
        this.noTechnicianAt = null;
        this.updatedAt = now;
    }

    public void markOffered(int wave, Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.OFFERED);
        this.status = BookingStatus.OFFERED;
        this.currentWave = wave;
        this.updatedAt = now;
    }

    public void markNoTechnician(Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.NO_TECHNICIAN);
        this.status = BookingStatus.NO_TECHNICIAN;
        this.noTechnicianAt = now;
        this.updatedAt = now;
    }

    public void markReassigning(Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.REASSIGNING);
        this.status = BookingStatus.REASSIGNING;
        this.assignedTechnicianId = null;
        this.assignedAt = null;
        this.enRouteAt = null;
        this.arrivedAt = null;
        this.reassignmentCount++;
        this.updatedAt = now;
    }

    public void markEnRoute(Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.EN_ROUTE);
        this.status = BookingStatus.EN_ROUTE;
        this.enRouteAt = now;
        this.updatedAt = now;
    }

    public void markArrived(Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.ARRIVED);
        this.status = BookingStatus.ARRIVED;
        this.arrivedAt = now;
        this.updatedAt = now;
    }

    public void restartFromNoTechnician(Instant now) {
        BookingStateMachine.assertCanTransition(this.status, BookingStatus.DISPATCHING);
        this.status = BookingStatus.DISPATCHING;
        this.noTechnicianAt = null;
        this.currentWave = 0;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getAddressId() {
        return addressId;
    }

    public UUID getServiceAreaId() {
        return serviceAreaId;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public UUID getIssueTypeId() {
        return issueTypeId;
    }

    public String getIssueDescription() {
        return issueDescription;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public Instant getScheduledFor() {
        return scheduledFor;
    }

    public boolean isOutsideOperatingHours() {
        return outsideOperatingHours;
    }

    public long getVisitFeePaise() {
        return visitFeePaise;
    }

    public boolean isVisitFeeIsPlaceholder() {
        return visitFeeIsPlaceholder;
    }

    public boolean isCancellationFeeEnabled() {
        return cancellationFeeEnabled;
    }

    public String getCancellationFeeSummary() {
        return cancellationFeeSummary;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public UUID getAssignedTechnicianId() {
        return assignedTechnicianId;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getEnRouteAt() {
        return enRouteAt;
    }

    public Instant getArrivedAt() {
        return arrivedAt;
    }

    public Instant getDispatchStartedAt() {
        return dispatchStartedAt;
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public int getReassignmentCount() {
        return reassignmentCount;
    }

    public Instant getNoTechnicianAt() {
        return noTechnicianAt;
    }

    public UUID getDispatchPolicyId() {
        return dispatchPolicyId;
    }

    public Integer getDispatchPolicyVersion() {
        return dispatchPolicyVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
