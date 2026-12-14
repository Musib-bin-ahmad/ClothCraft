package com.clothcraft.fabric;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.io.Serial;

/** Denim: a heavy fabric. Texture: diagonal twill lines. */
public class Denim extends AbstractFabric {

    @Serial
    private static final long serialVersionUID = 1L;

    public Denim() {
        super("Denim", 1.4);
    }

    @Override
    public void paintTexture(Graphics2D g, Rectangle2D bounds) {
        g.setStroke(new BasicStroke(0.8f));
        double h = bounds.getHeight();
        int i = 0;
        for (double x = bounds.getMinX() - h; x < bounds.getMaxX(); x += 2.2, i++) {
            g.setColor(i % 2 == 0 ? new Color(0, 0, 40, 30) : new Color(255, 255, 255, 16));
            g.draw(new Line2D.Double(x, bounds.getMaxY(), x + h, bounds.getMinY()));
        }
    }
}
