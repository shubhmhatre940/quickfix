package com.quickfix.presence.api;

import com.quickfix.shared.error.ApiException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/**
 * Pure server-side validator for Plan V2.0 Appendix A.1 technician presence transitions.
 */
public final class PresenceStateMachine {

    private static final Map<PresenceStatus, Set<PresenceStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(PresenceStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.OFFLINE,
                EnumSet.of(
                        PresenceStatus.OFFLINE,
                        PresenceStatus.WAITING_FOR_LOCATION,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.LOGIN_PENDING,
                EnumSet.of(
                        PresenceStatus.OFFLINE,
                        PresenceStatus.WAITING_FOR_LOCATION,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.WAITING_FOR_LOCATION,
                EnumSet.of(
                        PresenceStatus.WAITING_FOR_LOCATION,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.LOCATION_STALE,
                        PresenceStatus.OFFLINE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.AVAILABLE,
                EnumSet.of(
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.PAUSED,
                        PresenceStatus.BUSY,
                        PresenceStatus.LOCATION_STALE,
                        PresenceStatus.OFFLINE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.PAUSED,
                EnumSet.of(
                        PresenceStatus.PAUSED,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.LOCATION_STALE,
                        PresenceStatus.OFFLINE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.LOCATION_STALE,
                EnumSet.of(
                        PresenceStatus.LOCATION_STALE,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.PAUSED,
                        PresenceStatus.OFFLINE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(
                PresenceStatus.BUSY,
                EnumSet.of(
                        PresenceStatus.BUSY,
                        PresenceStatus.AVAILABLE,
                        PresenceStatus.LOCATION_STALE,
                        PresenceStatus.OFFLINE,
                        PresenceStatus.SUSPENDED));
        ALLOWED_TRANSITIONS.put(PresenceStatus.SUSPENDED, EnumSet.of(PresenceStatus.SUSPENDED, PresenceStatus.OFFLINE));
    }

    private PresenceStateMachine() {}

    public static boolean canTransition(PresenceStatus from, PresenceStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void assertCanTransition(PresenceStatus from, PresenceStatus to) {
        if (!canTransition(from, to)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_PRESENCE_TRANSITION",
                    "Cannot transition technician presence from " + from + " to " + to);
        }
    }
}
