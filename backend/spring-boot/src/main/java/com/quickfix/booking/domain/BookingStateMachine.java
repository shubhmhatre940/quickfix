package com.quickfix.booking.domain;

import com.quickfix.booking.api.BookingStatus;

public final class BookingStateMachine {

    private BookingStateMachine() {}

    public static boolean canTransition(BookingStatus from, BookingStatus to) {
        return com.quickfix.booking.api.BookingStateMachine.canTransition(from, to);
    }

    public static void assertCanTransition(BookingStatus from, BookingStatus to) {
        com.quickfix.booking.api.BookingStateMachine.assertCanTransition(from, to);
    }

    public static boolean canCancelBeforeAssignment(BookingStatus current) {
        return com.quickfix.booking.api.BookingStateMachine.canCancelBeforeAssignment(current);
    }
}
