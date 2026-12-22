package com.quickfix.booking.api;

public enum BookingStatus {
    CREATED,
    SEARCHING,
    DISPATCHING,
    OFFERED,
    ASSIGNED,
    EN_ROUTE,
    ARRIVED,
    QUOTE_PENDING,
    QUOTE_APPROVED,
    IN_PROGRESS,
    COMPLETION_PENDING,
    COMPLETED,
    DISPUTED,
    CANCELLED,
    NO_TECHNICIAN,
    REASSIGNING
}
