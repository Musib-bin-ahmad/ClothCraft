package com.clothcraft.service;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BackgroundRemoverTest {

    private final BackgroundRemover remover = new BackgroundRemover();

    /** A white 100 x 100 picture with a red square in the middle and a blue dot in a corner of the square. */
    private static BufferedImage sample() {
        BufferedImage img = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 100, 100);
        g.setColor(Color.RED);
        g.fillRect(30, 30, 40, 40);
        g.setColor(Color.BLUE);
        g.fillRect(32, 32, 6, 6);
        g.dispose();
        return img;
    }

    private static int alpha(BufferedImage img, int x, int y) {
        return img.getRGB(x, y) >>> 24;
    }

    @Test
    void plainBackgroundIsRemovedAndTheSubjectKept() {
        BufferedImage out = remover.removeFromEdges(sample(), 0.1, false);
        assertEquals(0, alpha(out, 2, 2));        // background
        assertEquals(0, alpha(out, 95, 50));
        assertEquals(255, alpha(out, 50, 50));    // red square
        assertEquals(255, alpha(out, 34, 34));    // blue dot
        assertEquals(0.84, BackgroundRemover.transparentShare(out), 0.01);
    }

    @Test
    void theOriginalImageIsNotChanged() {
        BufferedImage in = sample();
        remover.removeFromEdges(in, 0.1, true);
        assertEquals(255, alpha(in, 2, 2));
    }

    @Test
    void clickedRegionIsRemoved() {
        BufferedImage out = remover.removeRegion(sample(), 50, 50, 0.1, false);
        assertEquals(0, alpha(out, 50, 50));     // the red square is gone
        assertEquals(255, alpha(out, 34, 34));   // the blue dot (another color) stays
        assertEquals(255, alpha(out, 2, 2));     // the white background stays
    }

    @Test
    void clickOutsideTheImageChangesNothing() {
        BufferedImage out = remover.removeRegion(sample(), -5, 500, 0.1, false);
        assertEquals(0.0, BackgroundRemover.transparentShare(out), 1e-9);
    }

    @Test
    void trimCutsAwayTheEmptyBorder() {
        BufferedImage cut = remover.trim(remover.removeFromEdges(sample(), 0.1, false));
        assertEquals(40, cut.getWidth());
        assertEquals(40, cut.getHeight());
    }

    @Test
    void smoothEdgesMakeBorderPixelsPartlyTransparent() {
        BufferedImage img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 20, 20);
        g.setColor(new Color(225, 225, 225)); // almost white edge pixel
        g.fillRect(9, 5, 1, 10);
        g.setColor(Color.BLACK);
        g.fillRect(10, 5, 4, 10);
        g.dispose();
        BufferedImage out = remover.removeFromEdges(img, 0.05, true);
        int a = alpha(out, 9, 8);
        assertTrue(a > 0 && a < 255, "edge alpha was " + a);
        assertEquals(255, alpha(out, 12, 8));
    }

    @Test
    void inkMaskTurnsDarkIntoInkAndWhiteIntoNothing() {
        BufferedImage img = new BufferedImage(3, 1, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, 0x000000);
        img.setRGB(1, 0, 0xFFFFFF);
        img.setRGB(2, 0, 0x808080);
        BufferedImage mask = remover.toInkMask(img);
        assertEquals(255, alpha(mask, 0, 0));
        assertEquals(0, alpha(mask, 1, 0));
        int grey = alpha(mask, 2, 0);
        assertTrue(grey > 0 && grey < 255);
        assertEquals(0xFFFFFF, mask.getRGB(0, 0) & 0xFFFFFF);
    }

    @Test
    void colorDistance() {
        assertEquals(0.0, BackgroundRemover.distance(0xFFFFFFFF, 0xFFFFFFFF), 1e-9);
        assertEquals(1.0, BackgroundRemover.distance(0xFF000000, 0xFFFFFFFF), 1e-3);
        assertEquals(0.0, BackgroundRemover.distance(0x00123456, 0x00FFFFFF), 1e-9); // both transparent
    }
}
