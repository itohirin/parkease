# ParkEase Backend

Smart parking lot management: slot reservations and billing. Java 17, Maven, JUnit 5.

**Status:** Phase 0-2 done (project scaffold, domain model, billing engine). Reservation engine, concurrency
tests and REST API are next.

## Build and test

```
mvn test
```

## Layout

```
com.parkease
 ├─ domain      immutable entities and enums (ParkingLot, ParkingSlot, Reservation, RateCard, ParkingInvoice...)
 ├─ service     BillingService + DefaultBillingService
 └─ exception   ParkEaseException -> DomainValidationException, InvalidStateTransitionException
```

## Design decisions

- **Immutability.** Every domain type is a record or otherwise immutable. Lifecycle steps on `Reservation`
  (`checkedIn`, `completed`, `cancelled`, `markedNoShow`, `extendedTo`) return a new instance. This makes
  sharing across threads safe and lets repositories swap whole objects atomically.
- **Rules live in the enums.** `ReservationStatus.canTransitionTo` / `blocksSlot`, `SlotStatus.acceptsReservations`.
- **No float/double.** All money is `BigDecimal`, final amounts at scale 2, `HALF_UP`.
- **Injected `Clock`.** Nothing reads the system time directly, so tests use fixed dates (the spec examples are 2024).
- **Slot status is derived.** Availability for a time window is decided by reservation intervals; `SlotStatus`
  is a coarse indicator maintained on lifecycle events.

## Billing rules and assumptions

1. The grace period is free time at the start of the stay: billing starts at `checkIn + grace`.
   If that is not before check-out, the charge is 0.
2. The billable window is split at each midnight. Per calendar day, time is billed in 30-minute blocks
   (half the hourly rate each), partial blocks rounded **up**; an exact multiple does not round up.
   Computed in nanoseconds, so one second over a boundary starts a new block.
3. Each day's charge is capped at `dailyCap` (cap is per day, not per stay).
4. `overnightSurcharge` is added once per midnight strictly inside the stay. It is **outside** the cap.
   Check-in at 00:00 or check-out at exactly 00:00 does not count as crossing that midnight.
5. A block that straddles midnight is billed as one partial block on each side (per-day rounding), which follows
   "sum all daily charges".
6. `billedDurationMinutes` = (check-out - (check-in + grace)) in whole minutes, not rounded to blocks.
7. No discount rules exist, so `discountAmount` is 0. `totalAmount` is clamped at 0.
8. The spec's Case B writes day 1 as 07:00-23:59; the algorithm splits at exactly 00:00. Both give 34 blocks,
   so the expected Rp 270,000.00 is unchanged.
9. Case C in the spec gives only an hourly rate for MOTORCYCLE; the test fixture picks cap/surcharge values
   that do not affect the result.
10. `Reservation` has two fields beyond the spec, `lateCancellation` and `cancellationReason`, because the cancel
    operation returns a `Reservation` and must carry the late flag.

## Known gaps (to be addressed in later phases)

- Task 5 (Bonus) is referenced in the brief but its description is missing from the document.
