package com.quickfix.presence.api;

public enum LocationState {
    LIVE,
    DEGRADED,
    STALE,
    PERMISSION_DENIED,
    GPS_UNAVAILABLE,
    STOPPED
}
