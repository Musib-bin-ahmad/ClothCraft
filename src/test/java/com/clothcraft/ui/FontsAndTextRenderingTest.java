package com.clothcraft.ui;

import com.clothcraft.model.PrintArea;
import com.clothcraft.model.TextSticker;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FontsAndTextRenderingTest {

    @Test
    void bundledCalligraphyFontsAreAvailable() {
        boolean nastaliq = false, kufi = false;
        for (Fonts.Choice c : Fonts.choices()) {
            if (c.family() != null && c.family().contains("Nastaliq")) {
                nastaliq = true;
                assertTrue(Fonts.isArabicScript(c.family()));
            }
            if (c.family() != null && c.family().contains("Kufi")) {
                kufi = true;
            }
        }
        assertTrue(nastaliq && kufi);
    }

    @Test
    void twoLinesAreTallerThanOneAndTextIsHighResolution() {
        TextSticker one = new TextSticker("STAY WILD", PrintArea.FRONT, 0xFFFFFF);
        TextSticker two = new TextSticker("STAY\nWILD", PrintArea.FRONT, 0xFFFFFF);
        BufferedImage a = StickerImages.imageFor(one);
        BufferedImage b = StickerImages.imageFor(two);
        assertTrue(b.getHeight() > a.getHeight() * 1.6);
        assertTrue(a.getHeight() >= 150, "text is rendered large enough to stay sharp when zoomed");
    }

    @Test
    void urduTextIsDrawn() {
        TextSticker t = new TextSticker("محبت", PrintArea.FRONT, 0xFFFFFF);
        for (Fonts.Choice c : Fonts.choices()) {
            if (c.family() != null && c.family().contains("Nastaliq")) {
                t.setStyle(c.family(), false, false, false);
            }
        }
        BufferedImage img = StickerImages.imageFor(t);
        int ink = 0;
        for (int y = 0; y < img.getHeight(); y += 2) {
            for (int x = 0; x < img.getWidth(); x += 2) {
                if ((img.getRGB(x, y) >>> 24) > 128) {
                    ink++;
                }
            }
        }
        assertTrue(ink > 500, "the letters are really drawn");
    }

    @Test
    void smallVersionsAreHalvedFromTheBigImage() {
        TextSticker t = new TextSticker("SHARP", PrintArea.FRONT, 0xFFFFFF);
        BufferedImage full = StickerImages.imageFor(t);
        BufferedImage small = StickerImages.imageForWidth(t, full.getWidth() / 8.0);
        assertTrue(small.getWidth() < full.getWidth() / 3);
    }
}
