package com.quickfix.presence.api;

public enum PresenceStatus {
    OFFLINE,
    LOGIN_PENDING,
    WAITING_FOR_LOCATION,
    AVAILABLE,
    BUSY,
    PAUSED,
    LOCATION_STALE,
    SUSPENDED
}
