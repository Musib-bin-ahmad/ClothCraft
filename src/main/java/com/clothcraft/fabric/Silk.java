package com.clothcraft.fabric;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.io.Serial;

/** Silk: the most expensive fabric. Texture: soft diagonal sheen highlights. */
public class Silk extends AbstractFabric {

    @Serial
    private static final long serialVersionUID = 1L;

    public Silk() {
        super("Silk", 2.0);
    }

    @Override
    public void paintTexture(Graphics2D g, Rectangle2D bounds) {
        Paint old = g.getPaint();
        float x0 = (float) bounds.getMinX();
        float y0 = (float) bounds.getMinY();
        float w = (float) bounds.getWidth();
        // a repeating (cyclic) gradient gives several shiny bands across the shirt
        g.setPaint(new GradientPaint(x0, y0, new Color(255, 255, 255, 70),
                x0 + w / 4f, y0 + w / 4f, new Color(255, 255, 255, 0), true));
        g.fill(bounds);
        g.setPaint(new GradientPaint(x0, y0 + (float) bounds.getHeight(), new Color(0, 0, 0, 0),
                x0 + w, y0, new Color(0, 0, 0, 35)));
        g.fill(bounds);
        g.setPaint(old);
    }
}
