package com.clothcraft.model;

import java.io.Serial;
import java.io.Serializable;

/**
 * A styled part of a text layer, e.g. one word that is bigger or in another colour.
 * {@code start} and {@code end} are character positions in the text (end exclusive,
 * line breaks count as one character).
 *
 * @param size  size relative to the rest of the text (1 = same, 2 = twice as big)
 * @param rgb   own colour, or null for the colour of the text layer
 * @param bold  true for bold letters
 */
public record TextRun(int start, int end, double size, Integer rgb, boolean bold) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public TextRun {
        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("A text run needs 0 <= start < end");
        }
        size = Math.max(0.25, Math.min(4.0, size));
        rgb = rgb == null ? null : rgb & 0xFFFFFF;
    }

    /** True if this run changes nothing (normal size, no own colour, not bold). */
    public boolean isPlain() {
        return Math.abs(size - 1) < 1e-6 && rgb == null && !bold;
    }
}
