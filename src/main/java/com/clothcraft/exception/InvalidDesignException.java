package com.clothcraft.exception;

import java.io.Serial;

/** Thrown when a shirt design breaks one of the design rules. */
public class InvalidDesignException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidDesignException(String message) {
        super(message);
    }
}
