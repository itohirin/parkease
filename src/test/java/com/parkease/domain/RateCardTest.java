package com.parkease.domain;

import com.parkease.exception.DomainValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class RateCardTest {

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void defaultGraceIsFifteenMinutes() {
        RateCard card = RateCard.withDefaultGrace(VehicleType.CAR, bd("5000"), bd("120000"), bd("30000"));
        assertEquals(15, card.gracePeriodMinutes());
    }

    @Test
    void negativeMoneyOrGraceIsRejected() {
        assertThrows(DomainValidationException.class,
                () -> RateCard.withDefaultGrace(VehicleType.CAR, bd("-1"), bd("1"), bd("1")));
        assertThrows(DomainValidationException.class,
                () -> RateCard.withDefaultGrace(VehicleType.CAR, bd("1"), bd("-1"), bd("1")));
        assertThrows(DomainValidationException.class,
                () -> RateCard.withDefaultGrace(VehicleType.CAR, bd("1"), bd("1"), bd("-1")));
        assertThrows(DomainValidationException.class,
                () -> new RateCard(VehicleType.CAR, bd("1"), bd("1"), bd("1"), -5));
    }

    @Test
    void nullsAreRejected() {
        assertThrows(DomainValidationException.class,
                () -> RateCard.withDefaultGrace(null, bd("1"), bd("1"), bd("1")));
        assertThrows(DomainValidationException.class,
                () -> RateCard.withDefaultGrace(VehicleType.CAR, null, bd("1"), bd("1")));
    }
}
