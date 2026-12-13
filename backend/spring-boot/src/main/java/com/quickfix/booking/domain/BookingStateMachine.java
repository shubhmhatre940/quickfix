package com.quickfix.booking.domain;

import com.quickfix.booking.api.BookingStatus;
import java.util.Set;

public final class BookingStateMachine {

    private static final Set<BookingStatus> PRE_ASSIGNMENT_CANCELLABLE =
            Set.of(BookingStatus.CREATED, BookingStatus.SEARCHING, BookingStatus.OFFERED);

    private BookingStateMachine() {}

    public static boolean canCancelBeforeAssignment(BookingStatus current) {
        return current != null && PRE_ASSIGNMENT_CANCELLABLE.contains(current);
    }
}
