package com.quickfix.booking.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.error.ApiException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BookingStateMachineTest {

    @Test
    void validatesEveryAllowedAndForbiddenPhase5DispatchTransition() {
        Map<BookingStatus, Set<BookingStatus>> expected = new EnumMap<>(BookingStatus.class);
        expected.put(
                BookingStatus.CREATED,
                Set.of(BookingStatus.DISPATCHING, BookingStatus.ASSIGNED, BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.DISPATCHING,
                Set.of(
                        BookingStatus.OFFERED,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.OFFERED,
                Set.of(
                        BookingStatus.DISPATCHING,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.ASSIGNED,
                Set.of(BookingStatus.EN_ROUTE, BookingStatus.REASSIGNING, BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.EN_ROUTE,
                Set.of(BookingStatus.ARRIVED, BookingStatus.REASSIGNING, BookingStatus.CANCELLED));
        expected.put(BookingStatus.ARRIVED, Set.of(BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.NO_TECHNICIAN,
                Set.of(BookingStatus.DISPATCHING, BookingStatus.ASSIGNED, BookingStatus.CANCELLED));
        expected.put(
                BookingStatus.REASSIGNING,
                Set.of(
                        BookingStatus.DISPATCHING,
                        BookingStatus.OFFERED,
                        BookingStatus.ASSIGNED,
                        BookingStatus.NO_TECHNICIAN,
                        BookingStatus.CANCELLED));
        expected.put(BookingStatus.CANCELLED, Set.of());

        for (BookingStatus from : BookingStateMachine.PHASE5_STATUSES) {
            Set<BookingStatus> allowed = expected.get(from);
            assertThat(BookingStateMachine.allowedTransitions(from)).containsExactlyInAnyOrderElementsOf(allowed);
            for (BookingStatus to : BookingStatus.values()) {
                if (allowed.contains(to)) {
                    assertThat(BookingStateMachine.canTransition(from, to))
                            .as("Expected %s -> %s to be ALLOWED", from, to)
                            .isTrue();
                    BookingStateMachine.assertCanTransition(from, to);
                } else {
                    assertThat(BookingStateMachine.canTransition(from, to))
                            .as("Expected %s -> %s to be FORBIDDEN", from, to)
                            .isFalse();
                    assertThatThrownBy(() -> BookingStateMachine.assertCanTransition(from, to))
                            .isInstanceOf(ApiException.class)
                            .hasMessageContaining("not permitted");
                }
            }
        }
    }

    @Test
    void rejectsPhase6QuoteAndCompletionStatusesAndNullInputs() {
        assertThat(BookingStateMachine.canTransition(null, BookingStatus.DISPATCHING))
                .isFalse();
        assertThat(BookingStateMachine.canTransition(BookingStatus.CREATED, null))
                .isFalse();
        assertThat(BookingStateMachine.canTransition(BookingStatus.ARRIVED, BookingStatus.QUOTE_PENDING))
                .isFalse();
        assertThat(BookingStateMachine.canTransition(BookingStatus.ARRIVED, BookingStatus.IN_PROGRESS))
                .isFalse();
        assertThat(BookingStateMachine.canTransition(BookingStatus.ARRIVED, BookingStatus.COMPLETED))
                .isFalse();
        assertThat(BookingStateMachine.canTransition(BookingStatus.CANCELLED, BookingStatus.DISPATCHING))
                .isFalse();
    }
}
