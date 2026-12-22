package com.parkease.domain;

import java.util.EnumSet;
import java.util.Set;

/** Reservation lifecycle. The legal transitions live here so no caller can invent its own. */
public enum ReservationStatus {
    PENDING,
    ACTIVE,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    /** Only PENDING and ACTIVE reservations hold a slot for their time window. */
    public boolean blocksSlot() {
        return this == PENDING || this == ACTIVE;
    }

    public boolean isTerminal() {
        return allowedTargets().isEmpty();
    }

    public boolean canTransitionTo(ReservationStatus target) {
        return allowedTargets().contains(target);
    }

    private Set<ReservationStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(ACTIVE, CANCELLED, NO_SHOW);
            case ACTIVE -> EnumSet.of(COMPLETED, CANCELLED);
            case COMPLETED, CANCELLED, NO_SHOW -> EnumSet.noneOf(ReservationStatus.class);
        };
    }
}
