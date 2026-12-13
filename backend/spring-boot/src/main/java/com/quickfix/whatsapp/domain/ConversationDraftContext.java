package com.quickfix.whatsapp.domain;

import com.quickfix.booking.api.BookingLocationSource;
import com.quickfix.booking.api.BookingMediaDraftDto;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Serialised into {@code conversations.context_json} to preserve multi-step booking draft state.
 */
public class ConversationDraftContext {

    private int menuPage;
    private UUID categoryId;
    private String categoryLabel;
    private UUID serviceId;
    private String serviceLabel;
    private UUID issueTypeId;
    private String issueLabel;
    private String issueDescription;
    private List<BookingMediaDraftDto> media = new ArrayList<>();
    private BookingLocationSource locationSource;
    private String addressLine;
    private String landmark;
    private String pincode;
    private Double latitude;
    private Double longitude;
    private UUID serviceAreaId;
    private String areaName;
    private boolean outsideOperatingHours;
    private Instant scheduledFor;
    private UUID activeBookingId;
    private String activeBookingCode;

    public int getMenuPage() {
        return menuPage;
    }

    public void setMenuPage(int menuPage) {
        this.menuPage = menuPage;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryLabel() {
        return categoryLabel;
    }

    public void setCategoryLabel(String categoryLabel) {
        this.categoryLabel = categoryLabel;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public void setServiceId(UUID serviceId) {
        this.serviceId = serviceId;
    }

    public String getServiceLabel() {
        return serviceLabel;
    }

    public void setServiceLabel(String serviceLabel) {
        this.serviceLabel = serviceLabel;
    }

    public UUID getIssueTypeId() {
        return issueTypeId;
    }

    public void setIssueTypeId(UUID issueTypeId) {
        this.issueTypeId = issueTypeId;
    }

    public String getIssueLabel() {
        return issueLabel;
    }

    public void setIssueLabel(String issueLabel) {
        this.issueLabel = issueLabel;
    }

    public String getIssueDescription() {
        return issueDescription;
    }

    public void setIssueDescription(String issueDescription) {
        this.issueDescription = issueDescription;
    }

    public List<BookingMediaDraftDto> getMedia() {
        return media;
    }

    public void setMedia(List<BookingMediaDraftDto> media) {
        this.media = media != null ? new ArrayList<>(media) : new ArrayList<>();
    }

    public BookingLocationSource getLocationSource() {
        return locationSource;
    }

    public void setLocationSource(BookingLocationSource locationSource) {
        this.locationSource = locationSource;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public void setAddressLine(String addressLine) {
        this.addressLine = addressLine;
    }

    public String getLandmark() {
        return landmark;
    }

    public void setLandmark(String landmark) {
        this.landmark = landmark;
    }

    public String getPincode() {
        return pincode;
    }

    public void setPincode(String pincode) {
        this.pincode = pincode;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public UUID getServiceAreaId() {
        return serviceAreaId;
    }

    public void setServiceAreaId(UUID serviceAreaId) {
        this.serviceAreaId = serviceAreaId;
    }

    public String getAreaName() {
        return areaName;
    }

    public void setAreaName(String areaName) {
        this.areaName = areaName;
    }

    public boolean isOutsideOperatingHours() {
        return outsideOperatingHours;
    }

    public void setOutsideOperatingHours(boolean outsideOperatingHours) {
        this.outsideOperatingHours = outsideOperatingHours;
    }

    public Instant getScheduledFor() {
        return scheduledFor;
    }

    public void setScheduledFor(Instant scheduledFor) {
        this.scheduledFor = scheduledFor;
    }

    public UUID getActiveBookingId() {
        return activeBookingId;
    }

    public void setActiveBookingId(UUID activeBookingId) {
        this.activeBookingId = activeBookingId;
    }

    public String getActiveBookingCode() {
        return activeBookingCode;
    }

    public void setActiveBookingCode(String activeBookingCode) {
        this.activeBookingCode = activeBookingCode;
    }
}
