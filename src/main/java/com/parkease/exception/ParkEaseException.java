package com.parkease.exception;

/** Base type for all business-rule failures raised by the ParkEase backend. */
public abstract class ParkEaseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    protected ParkEaseException(String message) {
        super(message);
    }
}
