package com.parkease.domain;

import com.parkease.exception.DomainValidationException;

import java.math.BigDecimal;

/**
 * Pricing for one vehicle type. {@code dailyCap} is the maximum base charge per calendar day;
 * {@code overnightSurcharge} is a flat fee per midnight crossed and sits outside the cap.
 */
public record RateCard(
        VehicleType vehicleType,
        BigDecimal hourlyRate,
        BigDecimal dailyCap,
        BigDecimal overnightSurcharge,
        int gracePeriodMinutes) {

    public static final int DEFAULT_GRACE_PERIOD_MINUTES = 15;

    public RateCard {
        Guard.notNull(vehicleType, "vehicleType");
        Guard.nonNegative(hourlyRate, "hourlyRate");
        Guard.nonNegative(dailyCap, "dailyCap");
        Guard.nonNegative(overnightSurcharge, "overnightSurcharge");
        if (gracePeriodMinutes < 0) {
            throw new DomainValidationException("gracePeriodMinutes", "must not be negative");
        }
    }

    /** Convenience factory using the default 15 minute grace period. */
    public static RateCard withDefaultGrace(
            VehicleType vehicleType, BigDecimal hourlyRate, BigDecimal dailyCap, BigDecimal overnightSurcharge) {
        return new RateCard(vehicleType, hourlyRate, dailyCap, overnightSurcharge, DEFAULT_GRACE_PERIOD_MINUTES);
    }
}
