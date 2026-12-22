package com.parkease.domain;

import java.util.Comparator;

/**
 * An individual parking bay. Immutable: status changes produce a new instance via {@link #withStatus}.
 * {@code floorLevel} 0 is the ground floor.
 */
public record ParkingSlot(String slotId, VehicleType vehicleType, SlotStatus status, int floorLevel) {

    /** Slot selection strategy: lowest floor first, then lowest slotId alphabetically. */
    public static final Comparator<ParkingSlot> PREFERENCE_ORDER =
            Comparator.comparingInt(ParkingSlot::floorLevel).thenComparing(ParkingSlot::slotId);

    public ParkingSlot {
        slotId = Guard.notBlank(slotId, "slotId");
        Guard.notNull(vehicleType, "vehicleType");
        Guard.notNull(status, "status");
    }

    public static ParkingSlot available(String slotId, VehicleType vehicleType, int floorLevel) {
        return new ParkingSlot(slotId, vehicleType, SlotStatus.AVAILABLE, floorLevel);
    }

    public ParkingSlot withStatus(SlotStatus newStatus) {
        return new ParkingSlot(slotId, vehicleType, newStatus, floorLevel);
    }
}
