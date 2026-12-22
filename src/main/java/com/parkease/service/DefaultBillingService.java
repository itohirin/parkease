package com.parkease.service;

import com.parkease.domain.ParkingInvoice;
import com.parkease.domain.RateCard;
import com.parkease.domain.Reservation;
import com.parkease.domain.ReservationStatus;
import com.parkease.exception.DomainValidationException;
import com.parkease.exception.InvalidStateTransitionException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Billing rules (see README for the assumptions behind them):
 * <ol>
 *   <li>The grace period is free time at the start of the stay; billing starts at {@code start + grace}.</li>
 *   <li>The billable window is split at every midnight. Within each calendar day, time is billed in 30-minute
 *       blocks, rounding any partial block up, at half the hourly rate per block.</li>
 *   <li>Each day's charge is capped at {@code dailyCap}.</li>
 *   <li>One {@code overnightSurcharge} is added per midnight the vehicle stays through. It is not capped.</li>
 * </ol>
 * Stateless and thread-safe: no mutable fields, all arithmetic in BigDecimal, no float/double anywhere.
 */
public class DefaultBillingService implements BillingService {

    private static final Duration BLOCK = Duration.ofMinutes(30);
    private static final BigDecimal BLOCKS_PER_HOUR = BigDecimal.valueOf(2);
    private static final int MONEY_SCALE = 2;
    private static final RoundingMode MONEY_ROUNDING = RoundingMode.HALF_UP;

    private final Clock clock;
    private final Supplier<String> invoiceIdSupplier;

    public DefaultBillingService(Clock clock) {
        this(clock, () -> "INV-" + UUID.randomUUID());
    }

    public DefaultBillingService(Clock clock, Supplier<String> invoiceIdSupplier) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.invoiceIdSupplier = Objects.requireNonNull(invoiceIdSupplier, "invoiceIdSupplier");
    }

    @Override
    public ParkingInvoice generateInvoice(Reservation reservation, RateCard rateCard) {
        Objects.requireNonNull(reservation, "reservation");
        Objects.requireNonNull(rateCard, "rateCard");
        if (reservation.status() != ReservationStatus.COMPLETED) {
            throw new InvalidStateTransitionException(
                    "Invoice can only be generated for a COMPLETED reservation; "
                            + reservation.reservationId() + " is " + reservation.status());
        }
        if (rateCard.vehicleType() != reservation.vehicleType()) {
            throw new DomainValidationException("rateCard.vehicleType",
                    "is " + rateCard.vehicleType() + " but the reservation is for " + reservation.vehicleType());
        }

        Breakdown breakdown = compute(reservation.actualStartTime(), reservation.actualEndTime(), rateCard);
        BigDecimal discount = money(BigDecimal.ZERO); // no discount rules are defined yet
        BigDecimal total = money(breakdown.baseAmount().add(breakdown.overnightSurcharge())
                .subtract(discount).max(BigDecimal.ZERO));

        return new ParkingInvoice(
                invoiceIdSupplier.get(),
                reservation.reservationId(),
                reservation.customerId(),
                breakdown.billedDurationMinutes(),
                breakdown.baseAmount(),
                breakdown.overnightSurcharge(),
                discount,
                total,
                LocalDateTime.now(clock));
    }

    @Override
    public BigDecimal calculateAmount(LocalDateTime actualStart, LocalDateTime actualEnd, RateCard rateCard) {
        Breakdown breakdown = compute(actualStart, actualEnd, rateCard);
        return money(breakdown.baseAmount().add(breakdown.overnightSurcharge()));
    }

    // ---- core algorithm --------------------------------------------------------------------------------------

    private Breakdown compute(LocalDateTime start, LocalDateTime end, RateCard card) {
        Objects.requireNonNull(start, "actualStart");
        Objects.requireNonNull(end, "actualEnd");
        Objects.requireNonNull(card, "rateCard");
        if (end.isBefore(start)) {
            throw new DomainValidationException("actualEndTime", "must not be before actualStartTime");
        }

        LocalDateTime billableStart = start.plusMinutes(card.gracePeriodMinutes());
        if (!billableStart.isBefore(end)) {
            return Breakdown.NONE; // the whole stay fits inside the grace period
        }

        BigDecimal ratePerBlock = card.hourlyRate().divide(BLOCKS_PER_HOUR); // /2 always terminates, so exact
        BigDecimal base = BigDecimal.ZERO;

        LocalDateTime cursor = billableStart;
        while (cursor.isBefore(end)) {
            LocalDateTime nextMidnight = cursor.toLocalDate().plusDays(1).atStartOfDay();
            LocalDateTime segmentEnd = end.isBefore(nextMidnight) ? end : nextMidnight;

            long blocks = blocksFor(Duration.between(cursor, segmentEnd));
            BigDecimal dayCharge = ratePerBlock.multiply(BigDecimal.valueOf(blocks)).min(card.dailyCap());
            base = base.add(dayCharge);

            cursor = segmentEnd;
        }

        BigDecimal surcharge = card.overnightSurcharge()
                .multiply(BigDecimal.valueOf(midnightCrossings(start, end)));
        long billedMinutes = Duration.between(billableStart, end).toMinutes();

        return new Breakdown(billedMinutes, money(base), money(surcharge));
    }

    /** Number of 30-minute blocks needed to cover the duration; an exact multiple does not round up. */
    private static long blocksFor(Duration duration) {
        long blockNanos = BLOCK.toNanos();
        return Math.floorDiv(duration.toNanos() + blockNanos - 1, blockNanos);
    }

    /**
     * Midnights strictly inside (start, end). A stay that starts at 00:00 or ends at 00:00 does not "stay past"
     * that midnight, so neither boundary counts.
     */
    private static long midnightCrossings(LocalDateTime start, LocalDateTime end) {
        long crossings = 0;
        for (LocalDateTime m = start.toLocalDate().plusDays(1).atStartOfDay(); m.isBefore(end); m = m.plusDays(1)) {
            crossings++;
        }
        return crossings;
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(MONEY_SCALE, MONEY_ROUNDING);
    }

    private record Breakdown(long billedDurationMinutes, BigDecimal baseAmount, BigDecimal overnightSurcharge) {
        static final Breakdown NONE = new Breakdown(0, money(BigDecimal.ZERO), money(BigDecimal.ZERO));
    }
}
