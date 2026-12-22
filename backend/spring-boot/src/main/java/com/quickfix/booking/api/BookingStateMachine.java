package com.quickfix.booking.api;

import com.quickfix.shared.error.ApiException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/**
 * Validated Phase 5 booking dispatch & tracking state machine (Plan V2.0 Section 7.1 & Appendix A).
 * Covers CREATED, DISPATCHING, OFFERED, ASSIGNED, EN_ROUTE, ARRIVED, NO_TECHNICIAN, REASSIGNING, CANCELLED.
 * Phase 6 quote/job statuses (QUOTE_PENDING, QUOTE_APPROVED, IN_PROGRESS, COMPLETION_PENDING, COMPLETED)
 * are intentionally disallowed in Phase 5.
 */
public final class BookingStateMachine {

    public static final Set<BookingStatus> PHASE5_STATUSES = Set.of(
            BookingStatus.CREATED,
            BookingStatus.DISPATCHING,
            BookingStatus.OFFERED,
            BookingStatus.ASSIGNED,
            BookingStatus.EN_ROUTE,
            BookingStatus.ARRIVED,
            BookingStatus.NO_TECHNICIAN,
            BookingStatus.REASSIGNING,
            BookingStatus.CANCELLED);

    private static final Set<BookingStatus> PRE_ASSIGNMENT_CANCELLABLE = Set.of(
            BookingStatus.CREATED,
            BookingStatus.SEARCHING,
            BookingStatus.DISPATCHING,
            BookingStatus.OFFERED,
            BookingStatus.NO_TECHNICIAN,
            BookingStatus.REASSIGNING);

    private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED_TRANSITIONS = buildTransitionTable();

    private BookingStateMachine() {}

    private static Map<BookingStatus, Set<BookingStatus>> buildTransitionTable() {
        EnumMap<BookingStatus, Set<BookingStatus>> map = new EnumMap<>(BookingStatus.class);
        map.put(
                BookingStatus.CREATED,
                Set.of(BookingStatus.DISPATCHING, BookingStatus.ASSIGNED, BookingStatus.CANCELLED));
        map.put(
                BookingStatus.SEARCHING,
                Set.of(
                        BookingStatus.DISPATCHING,
                        BookingStatus.OFFERED,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        map.put(
                BookingStatus.DISPATCHING,
                Set.of(
                        BookingStatus.OFFERED,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        map.put(
                BookingStatus.OFFERED,
                Set.of(
                        BookingStatus.DISPATCHING,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        map.put(
                BookingStatus.ASSIGNED,
                Set.of(BookingStatus.EN_ROUTE, BookingStatus.REASSIGNING, BookingStatus.CANCELLED));
        map.put(
                BookingStatus.EN_ROUTE,
                Set.of(BookingStatus.ARRIVED, BookingStatus.REASSIGNING, BookingStatus.CANCELLED));
        map.put(BookingStatus.ARRIVED, Set.of(BookingStatus.CANCELLED));
        map.put(
                BookingStatus.NO_TECHNICIAN,
                Set.of(BookingStatus.DISPATCHING, BookingStatus.ASSIGNED, BookingStatus.CANCELLED));
        map.put(
                BookingStatus.REASSIGNING,
                Set.of(
                        BookingStatus.DISPATCHING,
                        BookingStatus.OFFERED,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        map.put(BookingStatus.CANCELLED, Set.of());
        return map;
    }

    public static boolean canTransition(BookingStatus from, BookingStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static void assertCanTransition(BookingStatus from, BookingStatus to) {
        if (!canTransition(from, to)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "INVALID_BOOKING_TRANSITION",
                    "Booking transition from " + from + " to " + to + " is not permitted");
        }
    }

    public static Set<BookingStatus> allowedTransitions(BookingStatus from) {
        if (from == null) {
            return Set.of();
        }
        return ALLOWED_TRANSITIONS.getOrDefault(from, Set.of());
    }

    public static boolean canCancelBeforeAssignment(BookingStatus current) {
        return current != null && PRE_ASSIGNMENT_CANCELLABLE.contains(current);
    }
}
