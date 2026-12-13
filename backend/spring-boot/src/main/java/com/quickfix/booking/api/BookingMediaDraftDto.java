package com.quickfix.booking.api;

public record BookingMediaDraftDto(
        String mediaType,
        String providerMediaId,
        String storageKey,
        String contentType,
        long sizeBytes,
        String sha256Checksum) {}
