package com.quickfix.presence.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quickfix.shared.error.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PresenceStateMachineTest {

    @Test
    void allowsValidPresenceLifecycleTransitions() {
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.OFFLINE, PresenceStatus.AVAILABLE))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.OFFLINE, PresenceStatus.WAITING_FOR_LOCATION))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.AVAILABLE, PresenceStatus.PAUSED))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.PAUSED, PresenceStatus.AVAILABLE))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.AVAILABLE, PresenceStatus.LOCATION_STALE))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.LOCATION_STALE, PresenceStatus.AVAILABLE))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.AVAILABLE, PresenceStatus.OFFLINE))
                .isTrue();
        assertThat(PresenceStateMachine.canTransition(PresenceStatus.SUSPENDED, PresenceStatus.OFFLINE))
                .isTrue();
    }

    @Test
    void rejectsIllegalPresenceTransitionsWithConflict() {
        assertThatThrownBy(
                        () -> PresenceStateMachine.assertCanTransition(PresenceStatus.OFFLINE, PresenceStatus.PAUSED))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException api = (ApiException) ex;
                    assertThat(api.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(api.getCode()).isEqualTo("INVALID_PRESENCE_TRANSITION");
                });

        assertThatThrownBy(() ->
                        PresenceStateMachine.assertCanTransition(PresenceStatus.SUSPENDED, PresenceStatus.AVAILABLE))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getCode()).isEqualTo("INVALID_PRESENCE_TRANSITION"));

        assertThatThrownBy(() -> PresenceStateMachine.assertCanTransition(PresenceStatus.OFFLINE, PresenceStatus.BUSY))
                .isInstanceOf(ApiException.class);
    }
}
