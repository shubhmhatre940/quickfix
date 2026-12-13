package com.quickfix.whatsapp.domain;

public enum OutboxStatus {
    PENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
    DEAD_LETTER
}
