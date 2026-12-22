package com.parkease.domain;

import com.parkease.exception.DomainValidationException;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/** Small validation helpers shared by the domain types. Package-private on purpose. */
final class Guard {

    private Guard() {
    }

    static <T> T notNull(T value, String field) {
        if (value == null) {
            throw new DomainValidationException(field, "must not be null");
        }
        return value;
    }

    static String notBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new DomainValidationException(field, "must not be blank");
        }
        return value.trim();
    }

    static String matches(String value, Pattern pattern, String field) {
        notNull(value, field);
        if (!pattern.matcher(value).matches()) {
            throw new DomainValidationException(field, "must match pattern " + pattern.pattern());
        }
        return value;
    }

    static BigDecimal nonNegative(BigDecimal value, String field) {
        notNull(value, field);
        if (value.signum() < 0) {
            throw new DomainValidationException(field, "must not be negative");
        }
        return value;
    }
}
