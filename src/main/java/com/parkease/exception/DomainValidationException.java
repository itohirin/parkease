package com.parkease.exception;

/**
 * Thrown when a value violates a domain invariant (blank id, negative rate, end before start...).
 * Carries the offending field so the API layer can build a structured error body later.
 */
public class DomainValidationException extends ParkEaseException {

    private static final long serialVersionUID = 1L;

    private final String field;
    private final String reason;

    public DomainValidationException(String field, String reason) {
        super(field + ": " + reason);
        this.field = field;
        this.reason = reason;
    }

    public String field() {
        return field;
    }

    public String reason() {
        return reason;
    }
}
