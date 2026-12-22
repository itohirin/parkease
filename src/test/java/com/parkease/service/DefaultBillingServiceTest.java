package com.parkease.service;

import com.parkease.domain.ParkingInvoice;
import com.parkease.domain.RateCard;
import com.parkease.domain.Reservation;
import com.parkease.domain.VehicleType;
import com.parkease.exception.DomainValidationException;
import com.parkease.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefaultBillingServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2024-03-15T06:00:00Z"), ZoneOffset.UTC);

    private final BillingService billing = new DefaultBillingService(FIXED_CLOCK, () -> "INV-TEST");

    /** Spec Case A rate card: CAR 5,000/h, cap 50,000, surcharge 20,000, 15 min grace. */
    private static final RateCard CAR = RateCard.withDefaultGrace(
            VehicleType.CAR, bd("5000"), bd("50000"), bd("20000"));

    /** Spec Case B rate card: TRUCK 15,000/h, cap 120,000, surcharge 30,000, 15 min grace. */
    private static final RateCard TRUCK = RateCard.withDefaultGrace(
            VehicleType.TRUCK, bd("15000"), bd("120000"), bd("30000"));

    /** Spec Case C gives only the hourly rate (3,000); cap and surcharge are irrelevant to that case. */
    private static final RateCard MOTORCYCLE = RateCard.withDefaultGrace(
            VehicleType.MOTORCYCLE, bd("3000"), bd("30000"), bd("10000"));

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static LocalDateTime dt(String iso) {
        return LocalDateTime.parse(iso);
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        // BigDecimal.equals is scale-sensitive, so this also asserts the result is at scale 2.
        assertEquals(new BigDecimal(expected), actual);
    }

    // ---- the three worked examples from the spec ------------------------------------------------------------

    @Test
    @DisplayName("Case A: 09:00-12:45 same day, 3h45m - 15m grace = 7 blocks")
    void caseA() {
        assertAmount("17500.00",
                billing.calculateAmount(dt("2024-03-15T09:00:00"), dt("2024-03-15T12:45:00"), CAR));
    }

    @Test
    @DisplayName("Case B (TRUCK): 07:00 to 09:00 next day, caps on both days plus one surcharge")
    void caseB() {
        assertAmount("270000.00",
                billing.calculateAmount(dt("2024-03-15T07:00:00"), dt("2024-03-16T09:00:00"), TRUCK));
    }

    @Test
    @DisplayName("Case C (MOTORCYCLE): 12 minute stay is fully inside the grace period")
    void caseC() {
        assertAmount("0.00",
                billing.calculateAmount(dt("2024-03-15T14:00:00"), dt("2024-03-15T14:12:00"), MOTORCYCLE));
    }

    // ---- block rounding ---------------------------------------------------------------------------------------

    @Test
    @DisplayName("Billable time that is an exact multiple of 30 minutes does not round up")
    void exactBlockBoundary() {
        // 45 min - 15 grace = exactly 30 min = 1 block
        assertAmount("2500.00",
                billing.calculateAmount(dt("2024-03-15T10:00:00"), dt("2024-03-15T10:45:00"), CAR));
    }

    @Test
    @DisplayName("One second past a block boundary starts another block")
    void oneSecondOverBoundary() {
        assertAmount("5000.00",
                billing.calculateAmount(dt("2024-03-15T10:00:00"), dt("2024-03-15T10:45:01"), CAR));
    }

    @Test
    @DisplayName("Stay exactly equal to the grace period is free")
    void stayEqualToGrace() {
        assertAmount("0.00",
                billing.calculateAmount(dt("2024-03-15T14:00:00"), dt("2024-03-15T14:15:00"), CAR));
    }

    @Test
    @DisplayName("Zero-length stay is free")
    void zeroLengthStay() {
        assertAmount("0.00",
                billing.calculateAmount(dt("2024-03-15T14:00:00"), dt("2024-03-15T14:00:00"), CAR));
    }

    // ---- daily cap and midnight handling -----------------------------------------------------------------------

    @Test
    @DisplayName("Charge exactly equal to the daily cap is unchanged")
    void chargeEqualToCap() {
        RateCard card = RateCard.withDefaultGrace(VehicleType.CAR, bd("5000"), bd("10000"), bd("30000"));
        // billable 4 blocks * 2,500 = 10,000 == cap
        assertAmount("10000.00",
                billing.calculateAmount(dt("2024-03-15T10:00:00"), dt("2024-03-15T12:15:00"), card));
    }

    @Test
    @DisplayName("Three calendar days: caps apply per day and two surcharges are added")
    void twoMidnightCrossings() {
        RateCard card = RateCard.withDefaultGrace(VehicleType.CAR, bd("5000"), bd("50000"), bd("20000"));
        // Day 1: 20:15-24:00 = 8 blocks = 20,000
        // Day 2: 48 blocks = 120,000 -> capped 50,000
        // Day 3: 00:00-08:00 = 16 blocks = 40,000
        // Surcharge: 2 * 20,000 = 40,000  => 150,000
        assertAmount("150000.00",
                billing.calculateAmount(dt("2024-03-15T20:00:00"), dt("2024-03-17T08:00:00"), card));
    }

    @Test
    @DisplayName("Checking out exactly at midnight does not count as staying past midnight")
    void checkoutExactlyAtMidnight() {
        // billable 22:15-24:00 = 1h45m = 4 blocks = 10,000, no surcharge
        assertAmount("10000.00",
                billing.calculateAmount(dt("2024-03-15T22:00:00"), dt("2024-03-16T00:00:00"), CAR));
    }

    @Test
    @DisplayName("Grace that spills past midnight bills only the part after midnight")
    void graceSpillsPastMidnight() {
        // billable 00:05-00:10 = 1 block = 2,500; stayed through one midnight => +20,000
        assertAmount("22500.00",
                billing.calculateAmount(dt("2024-03-15T23:50:00"), dt("2024-03-16T00:10:00"), CAR));
    }

    // ---- rounding ----------------------------------------------------------------------------------------------

    @Test
    @DisplayName("Rounds half up to 2 decimals (1666.665 -> 1666.67, not banker's 1666.66)")
    void roundsHalfUp() {
        RateCard card = RateCard.withDefaultGrace(VehicleType.CAR, bd("3333.33"), bd("999999"), bd("0"));
        assertAmount("1666.67",
                billing.calculateAmount(dt("2024-03-15T10:00:00"), dt("2024-03-15T10:45:00"), card));
    }

    @Test
    @DisplayName("Custom grace period is honoured")
    void customGracePeriod() {
        RateCard noGrace = new RateCard(VehicleType.CAR, bd("5000"), bd("50000"), bd("20000"), 0);
        assertAmount("2500.00",
                billing.calculateAmount(dt("2024-03-15T10:00:00"), dt("2024-03-15T10:30:00"), noGrace));
    }

    // ---- invalid input -----------------------------------------------------------------------------------------

    @Test
    void endBeforeStartIsRejected() {
        assertThrows(DomainValidationException.class,
                () -> billing.calculateAmount(dt("2024-03-15T12:00:00"), dt("2024-03-15T11:00:00"), CAR));
    }

    // ---- invoice generation ------------------------------------------------------------------------------------

    private static Reservation completed(VehicleType type, String actualStart, String actualEnd) {
        return Reservation.pending("RES-1", "LOT-JKT01", "A-01", type, "B 1234 XYZ", "CUST-001",
                        dt("2024-03-15T09:00:00"), dt("2024-03-15T13:00:00"))
                .checkedIn(dt(actualStart))
                .completed(dt(actualEnd));
    }

    @Test
    @DisplayName("Invoice for Case A carries all fields")
    void invoiceForCaseA() {
        ParkingInvoice invoice = billing.generateInvoice(
                completed(VehicleType.CAR, "2024-03-15T09:00:00", "2024-03-15T12:45:00"), CAR);

        assertEquals("INV-TEST", invoice.invoiceId());
        assertEquals("RES-1", invoice.reservationId());
        assertEquals("CUST-001", invoice.customerId());
        assertEquals(210, invoice.billedDurationMinutes());
        assertAmount("17500.00", invoice.baseAmount());
        assertAmount("0.00", invoice.overnightSurchargeApplied());
        assertAmount("0.00", invoice.discountAmount());
        assertAmount("17500.00", invoice.totalAmount());
        assertEquals(dt("2024-03-15T06:00:00"), invoice.generatedAt());
    }

    @Test
    @DisplayName("Invoice for Case B (TRUCK) splits base and surcharge")
    void invoiceForCaseB() {
        ParkingInvoice invoice = billing.generateInvoice(
                completed(VehicleType.TRUCK, "2024-03-15T07:00:00", "2024-03-16T09:00:00"), TRUCK);

        assertEquals(1545, invoice.billedDurationMinutes()); // 07:15 -> 09:00 next day = 25h45m
        assertAmount("240000.00", invoice.baseAmount());
        assertAmount("30000.00", invoice.overnightSurchargeApplied());
        assertAmount("270000.00", invoice.totalAmount());
    }

    @Test
    void invoiceRequiresCompletedReservation() {
        Reservation pending = Reservation.pending("RES-2", "LOT-JKT01", "A-01", VehicleType.CAR, "B 1234 XYZ",
                "CUST-001", dt("2024-03-15T09:00:00"), dt("2024-03-15T13:00:00"));
        assertThrows(InvalidStateTransitionException.class, () -> billing.generateInvoice(pending, CAR));
    }

    @Test
    void invoiceRejectsRateCardForOtherVehicleType() {
        RateCard motorcycle = RateCard.withDefaultGrace(VehicleType.MOTORCYCLE, bd("2000"), bd("20000"), bd("5000"));
        assertThrows(DomainValidationException.class, () -> billing.generateInvoice(
                completed(VehicleType.CAR, "2024-03-15T09:00:00", "2024-03-15T10:00:00"), motorcycle));
    }
}
