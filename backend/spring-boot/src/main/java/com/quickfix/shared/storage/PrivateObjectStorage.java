package com.quickfix.shared.storage;

public interface PrivateObjectStorage {

    StoredObjectRef store(String namespace, String contentType, byte[] content);

    byte[] load(String storageKey);

    void delete(String storageKey);
}
