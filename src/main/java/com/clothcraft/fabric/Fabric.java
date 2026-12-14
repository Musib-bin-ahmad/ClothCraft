package com.clothcraft.fabric;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.io.Serializable;

/**
 * Strategy interface for fabrics. Each fabric supplies its own price multiplier and
 * knows how to paint its own texture on top of the shirt color.
 * <p>
 * Graphics2D belongs to AWT (java.awt), not to Swing, so the fabric classes can still
 * be used and tested without opening a window (e.g. painting into a BufferedImage).
 */
public interface Fabric extends Serializable {

    /** Display name, e.g. "Cotton". */
    String getName();

    /** The base price of the shirt is multiplied by this value. */
    double getPriceMultiplier();

    /**
     * Paints the fabric texture. The caller has already filled the area with the shirt
     * color and set a clip, so the texture only needs to cover {@code bounds}.
     */
    void paintTexture(Graphics2D g, Rectangle2D bounds);
}
