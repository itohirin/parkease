package com.parkease.domain;

import com.parkease.exception.DomainValidationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Final bill for a completed reservation. All amounts are BigDecimal at scale 2. */
public record ParkingInvoice(
        String invoiceId,
        String reservationId,
        String customerId,
        long billedDurationMinutes,
        BigDecimal baseAmount,
        BigDecimal overnightSurchargeApplied,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        LocalDateTime generatedAt) {

    public ParkingInvoice {
        invoiceId = Guard.notBlank(invoiceId, "invoiceId");
        reservationId = Guard.notBlank(reservationId, "reservationId");
        customerId = Guard.notBlank(customerId, "customerId");
        if (billedDurationMinutes < 0) {
            throw new DomainValidationException("billedDurationMinutes", "must not be negative");
        }
        Guard.nonNegative(baseAmount, "baseAmount");
        Guard.nonNegative(overnightSurchargeApplied, "overnightSurchargeApplied");
        Guard.nonNegative(discountAmount, "discountAmount");
        Guard.nonNegative(totalAmount, "totalAmount");
        Guard.notNull(generatedAt, "generatedAt");
    }
}
