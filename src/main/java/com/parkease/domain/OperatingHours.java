package com.parkease.domain;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Open/close time per day of week. A day with no entry is closed. Immutable. */
public final class OperatingHours {

    /** Opening interval for one day: open at {@code opens} (inclusive), closed from {@code closes} (exclusive). */
    public record DailyHours(LocalTime opens, LocalTime closes) {
        public DailyHours {
            Guard.notNull(opens, "opens");
            Guard.notNull(closes, "closes");
            if (!opens.isBefore(closes)) {
                throw new com.parkease.exception.DomainValidationException("closes", "must be after opens");
            }
        }
    }

    private static final OperatingHours ALWAYS_OPEN = new OperatingHours(Map.of(), true);

    private final Map<DayOfWeek, DailyHours> hours;
    private final boolean alwaysOpen;

    private OperatingHours(Map<DayOfWeek, DailyHours> hours, boolean alwaysOpen) {
        this.hours = hours;
        this.alwaysOpen = alwaysOpen;
    }

    public static OperatingHours alwaysOpen() {
        return ALWAYS_OPEN;
    }

    public static OperatingHours of(Map<DayOfWeek, DailyHours> hoursByDay) {
        Guard.notNull(hoursByDay, "hoursByDay");
        Map<DayOfWeek, DailyHours> copy = new EnumMap<>(DayOfWeek.class);
        copy.putAll(hoursByDay);
        return new OperatingHours(Collections.unmodifiableMap(copy), false);
    }

    public static OperatingHours sameEveryDay(LocalTime opens, LocalTime closes) {
        DailyHours daily = new DailyHours(opens, closes);
        Map<DayOfWeek, DailyHours> all = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            all.put(day, daily);
        }
        return new OperatingHours(Collections.unmodifiableMap(all), false);
    }

    public boolean isOpenAt(LocalDateTime time) {
        Guard.notNull(time, "time");
        if (alwaysOpen) {
            return true;
        }
        DailyHours daily = hours.get(time.getDayOfWeek());
        if (daily == null) {
            return false;
        }
        LocalTime t = time.toLocalTime();
        return !t.isBefore(daily.opens()) && t.isBefore(daily.closes());
    }

    public Optional<DailyHours> hoursFor(DayOfWeek day) {
        return Optional.ofNullable(hours.get(day));
    }

    public boolean isAlwaysOpen() {
        return alwaysOpen;
    }
}
