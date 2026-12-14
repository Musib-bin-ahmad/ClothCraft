package com.clothcraft.service;

import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import java.util.ArrayList;

/**
 * A printed ("tagless") neck label inside the back of the shirt, like on most modern tees:
 * the brand, the size and the fabric with a care note. The lines are normal text layers on
 * {@link PrintArea#LABEL}, so they can be moved, recoloured or replaced afterwards.
 */
public final class LabelPreset {

    private LabelPreset() {
    }

    /**
     * Returns a copy of the design whose inside label shows the brand, the size and the fabric.
     * Earlier label layers are replaced.
     *
     * @param brand the brand name (blank: "CLOTHCRAFT")
     * @param ink   colour of the label text
     */
    public static Shirt apply(Shirt design, String brand, int ink) {
        Shirt result = design.copy();
        for (Sticker s : new ArrayList<>(result.getStickers(PrintArea.LABEL))) {
            result.removeSticker(s);
        }
        String name = brand == null || brand.isBlank() ? "CLOTHCRAFT" : brand.trim();
        if (name.length() > TextSticker.MAX_LENGTH) {
            name = name.substring(0, TextSticker.MAX_LENGTH);
        }
        result.addSticker(line(name, 44, 0.55, ink));
        result.addSticker(line("SIZE " + design.getSize().name(), 53, 0.32, ink));
        String fabric = design.getFabric() == null ? "COTTON" : design.getFabric().getName().toUpperCase();
        result.addSticker(line("100% " + fabric + " · 30°", 61, 0.5, ink));
        return result;
    }

    private static TextSticker line(String text, double y, double scale, int ink) {
        TextSticker t = new TextSticker(text, PrintArea.LABEL, PrintArea.LABEL.defaultX(), y, scale, ink);
        t.setStyle(null, true, false, true);
        return t;
    }
}
