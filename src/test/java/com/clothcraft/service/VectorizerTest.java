package com.clothcraft.service;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VectorizerTest {

    private static BufferedImage ring() {
        BufferedImage img = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fill(new Ellipse2D.Double(20, 20, 160, 160));
        g.setComposite(java.awt.AlphaComposite.Clear);
        g.fill(new Ellipse2D.Double(70, 70, 60, 60)); // a hole
        g.dispose();
        return img;
    }

    @Test
    void oneColourTraceKeepsTheShapeAndTheHole() {
        VectorArt art = Vectorizer.trace(ring(), 1, 1.0);
        assertEquals(1, art.layers().size());
        Rectangle2D b = art.layers().get(0).path().getBounds2D();
        assertEquals(20, b.getX(), 2);
        assertEquals(160, b.getWidth(), 3);
        BufferedImage back = art.render(200, null);
        assertTrue((back.getRGB(100, 100) >>> 24) < 30, "the hole stays empty");
        assertTrue((back.getRGB(40, 100) >>> 24) > 200, "the ring is filled");
    }

    @Test
    void colourLayersGetTheirColours() {
        BufferedImage img = new BufferedImage(100, 50, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x1F2A44));
        g.fillRect(0, 0, 50, 50);
        g.setColor(new Color(0xF5C518));
        g.fillRect(50, 0, 50, 50);
        g.dispose();
        VectorArt art = Vectorizer.trace(img, 2, 0.5);
        assertEquals(2, art.layers().size());
        BufferedImage back = art.render(100, null);
        assertEquals(0x1F2A44, back.getRGB(20, 25) & 0xFFFFFF, 0x080808);
        assertEquals(0xF5C518, back.getRGB(80, 25) & 0xFFFFFF, 0x080808);
    }

    @Test
    void sharpAtAnySizeAndSvgRoundTrip() {
        VectorArt art = Vectorizer.trace(ring(), 1, 1.0);
        VectorArt again = VectorArt.fromSvg(art.toSvg());
        assertEquals(art.width(), again.width(), 0.01);
        Rectangle2D a = art.layers().get(0).path().getBounds2D();
        Rectangle2D b = again.layers().get(0).path().getBounds2D();
        assertEquals(a.getWidth(), b.getWidth(), 0.05);
        // drawn 10 × bigger: the edge stays a clean step (no wide blur ramp like an enlarged bitmap)
        BufferedImage big = again.render(2000, 0x000000);
        int ramp = 0;
        for (int x = 150; x < 260; x++) {
            int alpha = big.getRGB(x, 1000) >>> 24;
            if (alpha > 10 && alpha < 245) {
                ramp++;
            }
        }
        assertTrue(ramp <= 3, "edge width in pixels: " + ramp);
    }

    @Test
    void emptyPictureGivesNoLayers() {
        assertTrue(Vectorizer.trace(new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), 3, 1).layers().isEmpty());
    }
}
