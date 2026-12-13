package com.quickfix.booking.domain;

import com.quickfix.booking.api.BookingLocationSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer_addresses")
public class CustomerAddressEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "service_area_id")
    private UUID serviceAreaId;

    @Column(name = "label", length = 60)
    private String label;

    @Column(name = "address_line", nullable = false, columnDefinition = "TEXT")
    private String addressLine;

    @Column(name = "landmark", length = 255)
    private String landmark;

    @Column(name = "pincode", length = 12)
    private String pincode;

    @Enumerated(EnumType.STRING)
    @Column(name = "location_source", nullable = false, length = 30)
    private BookingLocationSource locationSource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CustomerAddressEntity() {}

    public CustomerAddressEntity(
            UUID id,
            UUID customerId,
            UUID serviceAreaId,
            String label,
            String addressLine,
            String landmark,
            String pincode,
            BookingLocationSource locationSource,
            Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.serviceAreaId = serviceAreaId;
        this.label = label;
        this.addressLine = addressLine;
        this.landmark = landmark;
        this.pincode = pincode;
        this.locationSource = locationSource;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getServiceAreaId() {
        return serviceAreaId;
    }

    public String getLabel() {
        return label;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getLandmark() {
        return landmark;
    }

    public String getPincode() {
        return pincode;
    }

    public BookingLocationSource getLocationSource() {
        return locationSource;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
