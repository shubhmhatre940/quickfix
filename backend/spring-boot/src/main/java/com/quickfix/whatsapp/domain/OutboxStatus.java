package com.quickfix.whatsapp.domain;

public enum OutboxStatus {
    PENDING,
    PROCESSING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
    DEAD_LETTER
}
