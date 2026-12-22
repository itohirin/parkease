package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OperatingHoursTest {

    @Test
    void alwaysOpenIsAlwaysOpen() {
        assertTrue(OperatingHours.alwaysOpen().isOpenAt(LocalDateTime.parse("2024-03-17T03:00:00")));
    }

    @Test
    void opensInclusiveClosesExclusive() {
        OperatingHours hours = OperatingHours.sameEveryDay(LocalTime.of(6, 0), LocalTime.of(22, 0));
        assertFalse(hours.isOpenAt(LocalDateTime.parse("2024-03-15T05:59:59")));
        assertTrue(hours.isOpenAt(LocalDateTime.parse("2024-03-15T06:00:00")));
        assertTrue(hours.isOpenAt(LocalDateTime.parse("2024-03-15T21:59:59")));
        assertFalse(hours.isOpenAt(LocalDateTime.parse("2024-03-15T22:00:00")));
    }

    @Test
    void daysWithoutEntryAreClosed() {
        OperatingHours weekdaysOnly = OperatingHours.of(Map.of(
                DayOfWeek.FRIDAY, new OperatingHours.DailyHours(LocalTime.of(8, 0), LocalTime.of(17, 0))));
        assertTrue(weekdaysOnly.isOpenAt(LocalDateTime.parse("2024-03-15T10:00:00")));  // Friday
        assertFalse(weekdaysOnly.isOpenAt(LocalDateTime.parse("2024-03-16T10:00:00"))); // Saturday
    }

    @Test
    void closingMustBeAfterOpening() {
        assertThrows(DomainValidationException.class,
                () -> new OperatingHours.DailyHours(LocalTime.of(10, 0), LocalTime.of(10, 0)));
        assertThrows(DomainValidationException.class,
                () -> new OperatingHours.DailyHours(LocalTime.of(18, 0), LocalTime.of(9, 0)));
    }
}
