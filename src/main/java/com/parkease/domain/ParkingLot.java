package com.parkease.domain;

import com.parkease.exception.DomainValidationException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A parking lot and its slots, grouped by vehicle type. Immutable: the slot map is deep-copied on construction
 * and exposed read-only. Per-slot status changes are handled by the repository layer, not by mutating the lot.
 */
public record ParkingLot(
        String lotId,
        String name,
        String location,
        Map<VehicleType, List<ParkingSlot>> slots,
        OperatingHours operatingHours) {

    public static final Pattern LOT_ID_PATTERN = Pattern.compile("LOT-[A-Z0-9]{3,8}");

    public ParkingLot {
        Guard.matches(lotId, LOT_ID_PATTERN, "lotId");
        name = Guard.notBlank(name, "name");
        location = Guard.notBlank(location, "location");
        Guard.notNull(operatingHours, "operatingHours");
        slots = copyAndValidate(Guard.notNull(slots, "slots"));
    }

    public List<ParkingSlot> slotsFor(VehicleType vehicleType) {
        return slots.getOrDefault(vehicleType, List.of());
    }

    public List<ParkingSlot> allSlots() {
        return slots.values().stream().flatMap(List::stream).toList();
    }

    public Optional<ParkingSlot> findSlot(String slotId) {
        return allSlots().stream().filter(s -> s.slotId().equals(slotId)).findFirst();
    }

    private static Map<VehicleType, List<ParkingSlot>> copyAndValidate(Map<VehicleType, List<ParkingSlot>> input) {
        Map<VehicleType, List<ParkingSlot>> copy = new EnumMap<>(VehicleType.class);
        Set<String> seenSlotIds = new HashSet<>();

        for (Map.Entry<VehicleType, List<ParkingSlot>> entry : input.entrySet()) {
            VehicleType type = Guard.notNull(entry.getKey(), "slots.vehicleType");
            List<ParkingSlot> typed = new ArrayList<>();
            for (ParkingSlot slot : Guard.notNull(entry.getValue(), "slots." + type)) {
                Guard.notNull(slot, "slots." + type + ".slot");
                if (slot.vehicleType() != type) {
                    throw new DomainValidationException("slots",
                            "slot " + slot.slotId() + " is a " + slot.vehicleType() + " slot listed under " + type);
                }
                if (!seenSlotIds.add(slot.slotId())) {
                    throw new DomainValidationException("slots", "duplicate slotId " + slot.slotId());
                }
                typed.add(slot);
            }
            copy.put(type, Collections.unmodifiableList(typed));
        }
        return Collections.unmodifiableMap(copy);
    }
}
