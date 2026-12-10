package com.quickfix.shared.storage;

public record StoredObjectRef(String storageKey, long sizeBytes, String sha256Checksum) {}
