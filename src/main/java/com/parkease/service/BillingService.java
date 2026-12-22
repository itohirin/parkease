package com.parkease.service;

import com.parkease.domain.ParkingInvoice;
import com.parkease.domain.RateCard;
import com.parkease.domain.Reservation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface BillingService {

    /** Builds the invoice for a COMPLETED reservation using its actual check-in/check-out times. */
    ParkingInvoice generateInvoice(Reservation reservation, RateCard rateCard);

    /**
     * Charge for a stay before any discount: base amount plus overnight surcharges, scale 2, HALF_UP.
     */
    BigDecimal calculateAmount(LocalDateTime actualStart, LocalDateTime actualEnd, RateCard rateCard);
}
