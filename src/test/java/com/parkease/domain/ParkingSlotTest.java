package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParkingSlotTest {

    @Test
    void preferenceOrderIsLowestFloorThenSlotId() {
        ParkingSlot f1a = ParkingSlot.available("A-01", VehicleType.CAR, 1);
        ParkingSlot f0b = ParkingSlot.available("B-02", VehicleType.CAR, 0);
        ParkingSlot f0a = ParkingSlot.available("B-01", VehicleType.CAR, 0);

        List<ParkingSlot> sorted = List.of(f1a, f0b, f0a).stream().sorted(ParkingSlot.PREFERENCE_ORDER).toList();

        assertEquals(List.of(f0a, f0b, f1a), sorted);
    }

    @Test
    void withStatusReturnsNewInstanceAndLeavesOriginalAlone() {
        ParkingSlot slot = ParkingSlot.available("A-01", VehicleType.CAR, 0);
        ParkingSlot reserved = slot.withStatus(SlotStatus.RESERVED);

        assertEquals(SlotStatus.AVAILABLE, slot.status());
        assertEquals(SlotStatus.RESERVED, reserved.status());
        assertEquals(slot.slotId(), reserved.slotId());
    }

    @Test
    void blankIdOrNullFieldsRejected() {
        assertThrows(DomainValidationException.class, () -> ParkingSlot.available(" ", VehicleType.CAR, 0));
        assertThrows(DomainValidationException.class, () -> ParkingSlot.available("A-01", null, 0));
        assertThrows(DomainValidationException.class,
                () -> new ParkingSlot("A-01", VehicleType.CAR, null, 0));
    }
}
