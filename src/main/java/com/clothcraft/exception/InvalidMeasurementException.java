package com.clothcraft.exception;

import java.io.Serial;

/** Thrown when a body measurement for the size recommender is missing or out of range. */
public class InvalidMeasurementException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidMeasurementException(String message) {
        super(message);
    }
}
