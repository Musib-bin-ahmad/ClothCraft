package com.clothcraft.fabric;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.io.Serial;

/** Cotton: the cheapest fabric. Texture: a fine, soft dot pattern. */
public class Cotton extends AbstractFabric {

    @Serial
    private static final long serialVersionUID = 1L;

    public Cotton() {
        super("Cotton", 1.0);
    }

    @Override
    public void paintTexture(Graphics2D g, Rectangle2D bounds) {
        g.setColor(new Color(0, 0, 0, 22));
        int step = 4;
        for (int y = (int) bounds.getMinY(); y < bounds.getMaxY(); y += step) {
            int offset = ((y / step) % 2) * (step / 2);
            for (int x = (int) bounds.getMinX() + offset; x < bounds.getMaxX(); x += step) {
                g.fillRect(x, y, 1, 1);
            }
        }
    }
}
