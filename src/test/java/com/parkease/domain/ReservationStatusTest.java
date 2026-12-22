package com.parkease.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static com.parkease.domain.ReservationStatus.*;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationStatusTest {

    @Test
    void pendingCanBecomeActiveCancelledOrNoShow() {
        assertTrue(PENDING.canTransitionTo(ACTIVE));
        assertTrue(PENDING.canTransitionTo(CANCELLED));
        assertTrue(PENDING.canTransitionTo(NO_SHOW));
        assertFalse(PENDING.canTransitionTo(COMPLETED));
    }

    @Test
    void activeCanBecomeCompletedOrCancelled() {
        assertTrue(ACTIVE.canTransitionTo(COMPLETED));
        assertTrue(ACTIVE.canTransitionTo(CANCELLED));
        assertFalse(ACTIVE.canTransitionTo(NO_SHOW));
        assertFalse(ACTIVE.canTransitionTo(PENDING));
    }

    @ParameterizedTest
    @EnumSource(value = ReservationStatus.class, names = {"COMPLETED", "CANCELLED", "NO_SHOW"})
    void terminalStatesGoNowhere(ReservationStatus terminal) {
        assertTrue(terminal.isTerminal());
        for (ReservationStatus target : ReservationStatus.values()) {
            assertFalse(terminal.canTransitionTo(target));
        }
    }

    @Test
    void onlyPendingAndActiveBlockASlot() {
        assertTrue(PENDING.blocksSlot());
        assertTrue(ACTIVE.blocksSlot());
        assertFalse(COMPLETED.blocksSlot());
        assertFalse(CANCELLED.blocksSlot());
        assertFalse(NO_SHOW.blocksSlot());
    }

    @Test
    void maintenanceSlotsRejectReservations() {
        assertFalse(SlotStatus.MAINTENANCE.acceptsReservations());
        assertTrue(SlotStatus.AVAILABLE.acceptsReservations());
        assertTrue(SlotStatus.RESERVED.acceptsReservations());
    }
}
