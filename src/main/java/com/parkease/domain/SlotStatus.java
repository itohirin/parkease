package com.parkease.domain;

/**
 * Coarse, derived state of a slot. Whether a slot can take a booking for a specific time window is decided by
 * the reservation intervals; this status only says whether the slot is usable at all.
 */
public enum SlotStatus {
    AVAILABLE,
    RESERVED,
    OCCUPIED,
    MAINTENANCE;

    /** A slot under maintenance can never be booked; every other state can still accept non-overlapping bookings. */
    public boolean acceptsReservations() {
        return this != MAINTENANCE;
    }
}
