package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ParkingLotTest {

    private static ParkingLot lot(String id, Map<VehicleType, List<ParkingSlot>> slots) {
        return new ParkingLot(id, "Jakarta Central", "Jl. Sudirman", slots, OperatingHours.alwaysOpen());
    }

    private static Map<VehicleType, List<ParkingSlot>> sampleSlots() {
        Map<VehicleType, List<ParkingSlot>> slots = new EnumMap<>(VehicleType.class);
        slots.put(VehicleType.CAR, new ArrayList<>(List.of(
                ParkingSlot.available("A-01", VehicleType.CAR, 0),
                ParkingSlot.available("A-02", VehicleType.CAR, 0))));
        slots.put(VehicleType.MOTORCYCLE, new ArrayList<>(List.of(
                ParkingSlot.available("M-01", VehicleType.MOTORCYCLE, 1))));
        return slots;
    }

    @ParameterizedTest
    @ValueSource(strings = {"LOT-JKT01", "LOT-ABC", "LOT-A1B2C3D4"})
    void acceptsWellFormedLotIds(String id) {
        assertEquals(id, lot(id, sampleSlots()).lotId());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "JKT01", "LOT-jkt01", "LOT-AB", "LOT-ABCDEFGHI", "LOT-JK T1", "lot-JKT01"})
    void rejectsMalformedLotIds(String id) {
        assertThrows(DomainValidationException.class, () -> lot(id, sampleSlots()));
    }

    @Test
    void slotsAreDefensivelyCopied() {
        Map<VehicleType, List<ParkingSlot>> input = sampleSlots();
        ParkingLot lot = lot("LOT-JKT01", input);

        input.get(VehicleType.CAR).add(ParkingSlot.available("A-99", VehicleType.CAR, 0));
        input.remove(VehicleType.MOTORCYCLE);

        assertEquals(2, lot.slotsFor(VehicleType.CAR).size());
        assertEquals(1, lot.slotsFor(VehicleType.MOTORCYCLE).size());
    }

    @Test
    void exposedCollectionsAreReadOnly() {
        ParkingLot lot = lot("LOT-JKT01", sampleSlots());
        assertThrows(UnsupportedOperationException.class,
                () -> lot.slotsFor(VehicleType.CAR).add(ParkingSlot.available("A-99", VehicleType.CAR, 0)));
        assertThrows(UnsupportedOperationException.class, () -> lot.slots().clear());
    }

    @Test
    void slotListedUnderWrongVehicleTypeIsRejected() {
        Map<VehicleType, List<ParkingSlot>> slots = new EnumMap<>(VehicleType.class);
        slots.put(VehicleType.CAR, List.of(ParkingSlot.available("M-01", VehicleType.MOTORCYCLE, 0)));
        assertThrows(DomainValidationException.class, () -> lot("LOT-JKT01", slots));
    }

    @Test
    void duplicateSlotIdsAreRejectedEvenAcrossVehicleTypes() {
        Map<VehicleType, List<ParkingSlot>> slots = new EnumMap<>(VehicleType.class);
        slots.put(VehicleType.CAR, List.of(ParkingSlot.available("A-01", VehicleType.CAR, 0)));
        slots.put(VehicleType.TRUCK, List.of(ParkingSlot.available("A-01", VehicleType.TRUCK, 0)));
        assertThrows(DomainValidationException.class, () -> lot("LOT-JKT01", slots));
    }

    @Test
    void lookupHelpers() {
        ParkingLot lot = lot("LOT-JKT01", sampleSlots());
        assertEquals(3, lot.allSlots().size());
        assertTrue(lot.findSlot("M-01").isPresent());
        assertTrue(lot.findSlot("Z-99").isEmpty());
        assertTrue(lot.slotsFor(VehicleType.TRUCK).isEmpty());
    }
}
