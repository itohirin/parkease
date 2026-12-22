package com.parkease.exception;

/** Thrown when an operation is not allowed in the current lifecycle state (e.g. cancelling a COMPLETED reservation). */
public class InvalidStateTransitionException extends ParkEaseException {

    private static final long serialVersionUID = 1L;

    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
