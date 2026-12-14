package com.clothcraft.ui;

import com.clothcraft.model.TextSticker;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StickerImagesTransformTest {

    @Test
    void quarterTurnSwapsWidthAndHeight() {
        BufferedImage src = new BufferedImage(40, 10, BufferedImage.TYPE_INT_ARGB);
        BufferedImage r = StickerImages.transform(src, 90, false, false);
        assertEquals(10, r.getWidth(), 1);
        assertEquals(40, r.getHeight(), 1);
    }

    @Test
    void mirrorMovesThePixelToTheOtherSide() {
        BufferedImage src = new BufferedImage(10, 4, BufferedImage.TYPE_INT_ARGB);
        src.setRGB(0, 1, 0xFFFF0000);
        BufferedImage m = StickerImages.transform(src, 0, true, false);
        assertEquals(0xFF, m.getRGB(9, 1) >>> 24);
        assertEquals(0, m.getRGB(0, 1) >>> 24);
    }

    @Test
    void rotatedPrintKeepsItsRealSize() {
        TextSticker t = new TextSticker("ROTATE", com.clothcraft.model.PrintArea.FRONT, 0xFFFFFF);
        double w0 = ShirtPainter.stickerBounds(t).getWidth();
        t.setRotation(45);
        double w45 = ShirtPainter.stickerBounds(t).getWidth();
        assertTrue(w45 < w0 && w45 > w0 * 0.5, "a long text turned 45° is less wide but not tiny");
        assertTrue(StickerImages.widthFactor(t) < 1);
    }

    @Test
    void archedAndOutlinedTextIsTallerThanStraightText() {
        TextSticker t = new TextSticker("CHAMPIONS", com.clothcraft.model.PrintArea.BACK, 0xFFFFFF);
        BufferedImage straight = StickerImages.imageFor(t);
        t.setArched(true);
        t.setOutlineRgb(0);
        BufferedImage arched = StickerImages.imageFor(t);
        assertTrue((double) arched.getHeight() / arched.getWidth() > (double) straight.getHeight() / straight.getWidth());
    }
}
