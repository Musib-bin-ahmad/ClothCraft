package com.clothcraft.ui;

import com.clothcraft.model.Size;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import com.clothcraft.service.PatternSizes;
import com.clothcraft.service.PrintQuality;

import java.awt.image.BufferedImage;

/** Print quality (DPI) of a print at its current printed size; text is always sharp. */
final class QualityCheck {

    private static final PatternSizes SIZES = new PatternSizes();

    record Result(double dpi, PrintQuality.Grade grade, boolean vector) {
        String shortText() {
            return vector ? "vector" : Math.round(dpi) + " dpi";
        }
    }

    private QualityCheck() {
    }

    /** The quality of the print, or null for text layers and unreadable images. */
    static Result of(Sticker s, Size size) {
        if (s == null || s instanceof TextSticker) {
            return null;
        }
        if (ImageLoader.isVector(s.getImagePath())) {
            return new Result(Double.POSITIVE_INFINITY, PrintQuality.Grade.GREAT, true); // sharp at any size
        }
        BufferedImage base = StickerImages.baseImage(s);
        if (base == null) {
            return null;
        }
        double cm = Sticker.BASE_WIDTH * s.getScale() * SIZES.cmPerUnit(size);
        double dpi = PrintQuality.dpi(base.getWidth(), cm);
        return new Result(dpi, PrintQuality.grade(dpi), false);
    }
}
