package com.clothcraft.service;

import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import java.util.function.ToDoubleFunction;

/**
 * Name and number personalisation, like team jerseys in Nike By You or adidas: the name
 * across the shoulders, a big number below it on the back and, if wanted, a small number
 * on the chest. The layers are normal text layers, so they can still be moved or changed.
 */
public final class Personalization {

    /** Height of the letters (shirt units) – about 5 cm for the name and 22 cm for the number. */
    public static final double NAME_HEIGHT = 16;
    public static final double NUMBER_HEIGHT = 70;
    public static final double CHEST_NUMBER_HEIGHT = 22;
    /** The widest a name may get (shirt units). */
    public static final double MAX_WIDTH = 120;

    /** How the name and number look. */
    public record Style(int inkRgb, Integer outlineRgb, String fontName, boolean archedName) {
    }

    private Personalization() {
    }

    /**
     * Returns a copy of the design with the name and number added.
     *
     * @param name        may be blank (then only the number)
     * @param number      may be blank (then only the name); digits only, at most 3
     * @param chestNumber also put a small number on the front
     * @param aspect      height / width of a text layer as it is drawn (from the GUI)
     * @throws IllegalArgumentException if both are blank or the number is not 0 – 999
     */
    public static Shirt apply(Shirt design, String name, String number, Style style, boolean chestNumber,
                              ToDoubleFunction<Sticker> aspect) {
        String n = name == null ? "" : name.trim();
        String num = number == null ? "" : number.trim();
        if (n.isEmpty() && num.isEmpty()) {
            throw new IllegalArgumentException("Enter a name or a number");
        }
        if (!num.isEmpty() && !num.matches("\\d{1,3}")) {
            throw new IllegalArgumentException("The number must be 0 – 999");
        }
        Shirt result = design.copy();
        double y = 80;
        if (!n.isEmpty()) {
            TextSticker t = text(n, PrintArea.BACK, style);
            t.setArched(style.archedName());
            size(t, NAME_HEIGHT * (style.archedName() ? 1.6 : 1), aspect, 76);
            result.addSticker(t);
            y = 80 + NAME_HEIGHT * (style.archedName() ? 1.3 : 0.5) + 6;
        }
        if (!num.isEmpty()) {
            TextSticker t = text(num, PrintArea.BACK, style);
            size(t, NUMBER_HEIGHT, aspect, n.isEmpty() ? 120 : y + NUMBER_HEIGHT / 2);
            result.addSticker(t);
            if (chestNumber) {
                TextSticker c = text(num, PrintArea.FRONT, style);
                c.setPosition(174, 112);
                size(c, CHEST_NUMBER_HEIGHT, aspect, 112);
                c.setPosition(174, 112);
                result.addSticker(c);
            }
        }
        return result;
    }

    private static TextSticker text(String s, PrintArea area, Style style) {
        TextSticker t = new TextSticker(s, area, style.inkRgb());
        t.setStyle(style.fontName(), true, false, true);
        t.setOutlineRgb(style.outlineRgb());
        return t;
    }

    /** Scales the layer so it is {@code height} tall (but not wider than MAX_WIDTH) and centres it at y. */
    private static void size(TextSticker t, double height, ToDoubleFunction<Sticker> aspect, double y) {
        double a = Math.max(0.05, aspect.applyAsDouble(t));
        double width = Math.min(MAX_WIDTH, height / a);
        t.setScale(width / Sticker.BASE_WIDTH);
        t.setPosition(t.getArea().defaultX(), y);
    }
}
