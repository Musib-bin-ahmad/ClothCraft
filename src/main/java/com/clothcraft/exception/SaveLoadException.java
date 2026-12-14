package com.clothcraft.exception;

import java.io.Serial;

/** Thrown when a design or the order history cannot be written or read. */
public class SaveLoadException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    public SaveLoadException(String message) {
        super(message);
    }

    public SaveLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
