package com.clothcraft.fabric;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.io.Serial;

/** Linen: a light, breathable fabric. Texture: an irregular woven cross-hatch. */
public class Linen extends AbstractFabric {

    @Serial
    private static final long serialVersionUID = 1L;

    public Linen() {
        super("Linen", 1.3);
    }

    @Override
    public void paintTexture(Graphics2D g, Rectangle2D bounds) {
        g.setStroke(new BasicStroke(0.8f));
        int i = 0;
        for (double y = bounds.getMinY(); y < bounds.getMaxY(); y += 3, i++) {
            // every few threads are a bit thicker ("slubs"), typical for linen
            g.setColor(new Color(90, 70, 40, i % 5 == 0 ? 45 : 22));
            g.draw(new Line2D.Double(bounds.getMinX(), y, bounds.getMaxX(), y));
        }
        i = 0;
        for (double x = bounds.getMinX(); x < bounds.getMaxX(); x += 3, i++) {
            g.setColor(new Color(90, 70, 40, i % 7 == 0 ? 40 : 18));
            g.draw(new Line2D.Double(x, bounds.getMinY(), x, bounds.getMaxY()));
        }
    }
}
