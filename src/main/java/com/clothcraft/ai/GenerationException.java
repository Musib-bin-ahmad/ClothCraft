package com.clothcraft.ai;

import java.io.Serial;

/**
 * The AI service could not make an image (no key, no internet, no quota, refused prompt, ...).
 * The message is short and meant for the user; {@link #getDetails()} keeps the full answer.
 */
public class GenerationException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Why it failed, so the dialog can offer the right way out. */
    public enum Reason { NO_KEY, BAD_KEY, NO_QUOTA, TOO_MANY, NETWORK, REFUSED, OTHER }

    private final Reason reason;
    private final String details;

    public GenerationException(String message) {
        this(Reason.OTHER, message, null, null);
    }

    public GenerationException(String message, Throwable cause) {
        this(Reason.OTHER, message, null, cause);
    }

    public GenerationException(Reason reason, String message, String details) {
        this(reason, message, details, null);
    }

    public GenerationException(Reason reason, String message, String details, Throwable cause) {
        super(message, cause);
        this.reason = reason == null ? Reason.OTHER : reason;
        this.details = details;
    }

    public Reason getReason() {
        return reason;
    }

    /** The full technical answer of the service (may be null). */
    public String getDetails() {
        return details;
    }

    /** True if switching to another AI service is the sensible fix. */
    public boolean suggestsOtherProvider() {
        return reason == Reason.NO_QUOTA || reason == Reason.BAD_KEY || reason == Reason.NO_KEY;
    }
}
