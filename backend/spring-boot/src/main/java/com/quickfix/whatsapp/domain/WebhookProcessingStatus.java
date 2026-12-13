package com.quickfix.whatsapp.domain;

public enum WebhookProcessingStatus {
    RECEIVED,
    PROCESSING,
    PROCESSED,
    IGNORED_DUPLICATE,
    IGNORED_OUT_OF_ORDER,
    FAILED
}
