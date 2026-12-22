package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import com.parkease.exception.InvalidStateTransitionException;

import java.time.LocalDateTime;

/**
 * A booking of one slot for a planned time window. Immutable: every lifecycle step returns a new instance,
 * so a reservation can be shared between threads safely and the repository swaps whole objects atomically.
 *
 * <p>{@code lateCancellation} and {@code cancellationReason} are additions to the spec'd fields: the cancel
 * operation returns a Reservation and the spec requires the late-cancellation flag on that result.
 */
public record Reservation(
        String reservationId,
        String lotId,
        String slotId,
        VehicleType vehicleType,
        String licensePlate,
        String customerId,
        LocalDateTime plannedStartTime,
        LocalDateTime plannedEndTime,
        LocalDateTime actualStartTime,
        LocalDateTime actualEndTime,
        ReservationStatus status,
        boolean lateCancellation,
        String cancellationReason) {

    public Reservation {
        reservationId = Guard.notBlank(reservationId, "reservationId");
        Guard.matches(lotId, ParkingLot.LOT_ID_PATTERN, "lotId");
        slotId = Guard.notBlank(slotId, "slotId");
        Guard.notNull(vehicleType, "vehicleType");
        licensePlate = Guard.notBlank(licensePlate, "licensePlate");
        customerId = Guard.notBlank(customerId, "customerId");
        Guard.notNull(plannedStartTime, "plannedStartTime");
        Guard.notNull(plannedEndTime, "plannedEndTime");
        Guard.notNull(status, "status");
        if (!plannedStartTime.isBefore(plannedEndTime)) {
            throw new DomainValidationException("plannedEndTime", "must be after plannedStartTime");
        }
        if (actualStartTime != null && actualEndTime != null && actualEndTime.isBefore(actualStartTime)) {
            throw new DomainValidationException("actualEndTime", "must not be before actualStartTime");
        }
        if ((status == ReservationStatus.ACTIVE || status == ReservationStatus.COMPLETED) && actualStartTime == null) {
            throw new DomainValidationException("actualStartTime", "required for status " + status);
        }
        if (status == ReservationStatus.COMPLETED && actualEndTime == null) {
            throw new DomainValidationException("actualEndTime", "required for status COMPLETED");
        }
    }

    /** New reservation in PENDING state. The id is supplied by the caller (the service generates it). */
    public static Reservation pending(
            String reservationId,
            String lotId,
            String slotId,
            VehicleType vehicleType,
            String licensePlate,
            String customerId,
            LocalDateTime plannedStart,
            LocalDateTime plannedEnd) {
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStart, plannedEnd, null, null, ReservationStatus.PENDING, false, null);
    }

    // ---- lifecycle transitions -------------------------------------------------------------------------------

    public Reservation checkedIn(LocalDateTime actualStart) {
        requireTransitionTo(ReservationStatus.ACTIVE);
        Guard.notNull(actualStart, "actualStartTime");
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStartTime, plannedEndTime, actualStart, null, ReservationStatus.ACTIVE, false, null);
    }

    public Reservation completed(LocalDateTime actualEnd) {
        requireTransitionTo(ReservationStatus.COMPLETED);
        Guard.notNull(actualEnd, "actualEndTime");
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStartTime, plannedEndTime, actualStartTime, actualEnd, ReservationStatus.COMPLETED,
                false, null);
    }

    public Reservation cancelled(String reason, boolean late) {
        requireTransitionTo(ReservationStatus.CANCELLED);
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStartTime, plannedEndTime, actualStartTime, null, ReservationStatus.CANCELLED,
                late, reason);
    }

    public Reservation markedNoShow() {
        requireTransitionTo(ReservationStatus.NO_SHOW);
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStartTime, plannedEndTime, null, null, ReservationStatus.NO_SHOW, false, null);
    }

    /** Extend an ACTIVE reservation. Conflict checking against other bookings is the engine's job. */
    public Reservation extendedTo(LocalDateTime newEnd) {
        if (status != ReservationStatus.ACTIVE) {
            throw new InvalidStateTransitionException(
                    "Only ACTIVE reservations can be extended; " + reservationId + " is " + status);
        }
        Guard.notNull(newEnd, "newEndTime");
        if (!newEnd.isAfter(plannedEndTime)) {
            throw new DomainValidationException("newEndTime", "must be after the current plannedEndTime");
        }
        return new Reservation(reservationId, lotId, slotId, vehicleType, licensePlate, customerId,
                plannedStartTime, newEnd, actualStartTime, actualEndTime, status, lateCancellation,
                cancellationReason);
    }

    // ---- queries ---------------------------------------------------------------------------------------------

    /**
     * True when this reservation holds its slot (PENDING/ACTIVE) and its planned window overlaps
     * {@code [start, end)}. Windows are half-open, so back-to-back bookings do not conflict.
     */
    public boolean blocksSlotDuring(LocalDateTime start, LocalDateTime end) {
        return status.blocksSlot() && plannedStartTime.isBefore(end) && start.isBefore(plannedEndTime);
    }

    private void requireTransitionTo(ReservationStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(
                    "Reservation " + reservationId + " cannot go from " + status + " to " + target);
        }
    }
}
