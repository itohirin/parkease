package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import com.parkease.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ReservationTest {

    private static LocalDateTime dt(String iso) {
        return LocalDateTime.parse(iso);
    }

    private static Reservation pending() {
        return Reservation.pending("RES-1", "LOT-JKT01", "A-01", VehicleType.CAR, "B 1234 XYZ", "CUST-001",
                dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00"));
    }

    @Test
    void newReservationIsPendingWithNoActualTimes() {
        Reservation r = pending();
        assertEquals(ReservationStatus.PENDING, r.status());
        assertNull(r.actualStartTime());
        assertNull(r.actualEndTime());
        assertFalse(r.lateCancellation());
    }

    @Test
    void licensePlateIsTrimmed() {
        Reservation r = Reservation.pending("RES-1", "LOT-JKT01", "A-01", VehicleType.CAR, "  B 1234 XYZ ",
                "CUST-001", dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00"));
        assertEquals("B 1234 XYZ", r.licensePlate());
    }

    @Test
    void startMustBeBeforeEnd() {
        assertThrows(DomainValidationException.class, () -> Reservation.pending("RES-1", "LOT-JKT01", "A-01",
                VehicleType.CAR, "B 1", "C-1", dt("2024-03-15T11:00:00"), dt("2024-03-15T11:00:00")));
        assertThrows(DomainValidationException.class, () -> Reservation.pending("RES-1", "LOT-JKT01", "A-01",
                VehicleType.CAR, "B 1", "C-1", dt("2024-03-15T12:00:00"), dt("2024-03-15T11:00:00")));
    }

    @Test
    void invalidLotIdOrBlankFieldsAreRejected() {
        assertThrows(DomainValidationException.class, () -> Reservation.pending("RES-1", "jkt01", "A-01",
                VehicleType.CAR, "B 1", "C-1", dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00")));
        assertThrows(DomainValidationException.class, () -> Reservation.pending("RES-1", "LOT-JKT01", "A-01",
                VehicleType.CAR, " ", "C-1", dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00")));
        assertThrows(DomainValidationException.class, () -> Reservation.pending("RES-1", "LOT-JKT01", "A-01",
                null, "B 1", "C-1", dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00")));
    }

    @Test
    void happyPathPendingToActiveToCompleted() {
        Reservation pending = pending();
        Reservation active = pending.checkedIn(dt("2024-03-15T09:05:00"));
        Reservation done = active.completed(dt("2024-03-15T10:50:00"));

        assertEquals(ReservationStatus.ACTIVE, active.status());
        assertEquals(dt("2024-03-15T09:05:00"), active.actualStartTime());
        assertEquals(ReservationStatus.COMPLETED, done.status());
        assertEquals(dt("2024-03-15T10:50:00"), done.actualEndTime());
        assertEquals(ReservationStatus.PENDING, pending.status(), "original must be unchanged (immutable)");
    }

    @Test
    void cannotCompleteAPendingReservation() {
        assertThrows(InvalidStateTransitionException.class, () -> pending().completed(dt("2024-03-15T10:00:00")));
    }

    @Test
    void cannotCancelACompletedReservation() {
        Reservation done = pending().checkedIn(dt("2024-03-15T09:00:00")).completed(dt("2024-03-15T10:00:00"));
        assertThrows(InvalidStateTransitionException.class, () -> done.cancelled("changed mind", false));
    }

    @Test
    void checkoutBeforeCheckinTimeIsRejected() {
        Reservation active = pending().checkedIn(dt("2024-03-15T09:30:00"));
        assertThrows(DomainValidationException.class, () -> active.completed(dt("2024-03-15T09:00:00")));
    }

    @Test
    void cancellationRecordsReasonAndLateFlag() {
        Reservation cancelled = pending().cancelled("plans changed", true);
        assertEquals(ReservationStatus.CANCELLED, cancelled.status());
        assertEquals("plans changed", cancelled.cancellationReason());
        assertTrue(cancelled.lateCancellation());
    }

    @Test
    void noShowIsReachableFromPendingOnly() {
        assertEquals(ReservationStatus.NO_SHOW, pending().markedNoShow().status());
        Reservation active = pending().checkedIn(dt("2024-03-15T09:00:00"));
        assertThrows(InvalidStateTransitionException.class, active::markedNoShow);
    }

    @Test
    void extensionOnlyForActiveAndOnlyForward() {
        assertThrows(InvalidStateTransitionException.class, () -> pending().extendedTo(dt("2024-03-15T12:00:00")));

        Reservation active = pending().checkedIn(dt("2024-03-15T09:00:00"));
        assertEquals(dt("2024-03-15T12:00:00"), active.extendedTo(dt("2024-03-15T12:00:00")).plannedEndTime());
        assertThrows(DomainValidationException.class, () -> active.extendedTo(dt("2024-03-15T11:00:00")));
        assertThrows(DomainValidationException.class, () -> active.extendedTo(dt("2024-03-15T10:00:00")));
    }

    @Test
    void overlapUsesHalfOpenIntervals() {
        Reservation r = pending(); // 09:00-11:00
        assertTrue(r.blocksSlotDuring(dt("2024-03-15T10:00:00"), dt("2024-03-15T12:00:00")));
        assertTrue(r.blocksSlotDuring(dt("2024-03-15T08:00:00"), dt("2024-03-15T09:30:00")));
        assertTrue(r.blocksSlotDuring(dt("2024-03-15T09:30:00"), dt("2024-03-15T10:00:00")), "fully inside");
        assertFalse(r.blocksSlotDuring(dt("2024-03-15T11:00:00"), dt("2024-03-15T12:00:00")), "starts at our end");
        assertFalse(r.blocksSlotDuring(dt("2024-03-15T08:00:00"), dt("2024-03-15T09:00:00")), "ends at our start");
    }

    @Test
    void cancelledReservationNoLongerBlocksTheSlot() {
        Reservation cancelled = pending().cancelled("x", false);
        assertFalse(cancelled.blocksSlotDuring(dt("2024-03-15T09:00:00"), dt("2024-03-15T11:00:00")));
    }
}
