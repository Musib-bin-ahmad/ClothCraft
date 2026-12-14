package com.clothcraft.service;

import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import java.util.ArrayList;
import java.util.List;

/**
 * Suggests different designs for one print: where to place it (big on the chest, small
 * logo, on the back, on a sleeve, repeated) and how to colour it (inverted, tonal, accent).
 * Every idea is a complete, valid copy of the current shirt; the current design itself is
 * never changed. Ideas that would break a design rule are left out.
 */
public class DesignIdeas {

    /** One suggestion: a name, a short description, the design, and the side to show it from. */
    public record Idea(String name, String description, Shirt design, PrintArea showSide) {
    }

    private static final int VIOLET = 0x8B5CF6, PINK = 0xEC4899, GOLD = 0xD4A93C;

    private final DesignValidator validator = new DesignValidator();

    public List<Idea> generate(Shirt current, Sticker print) {
        int index = current.getStickers().indexOf(print);
        if (index < 0) {
            throw new IllegalArgumentException("The print is not on this shirt");
        }
        boolean recolourable = print.getTintRgb() != null;
        boolean sleeves = current.getSleeves() != SleeveType.SLEEVELESS;
        List<Idea> ideas = new ArrayList<>();

        add(ideas, "Centre statement", "Big and bold in the middle of the chest", PrintArea.FRONT,
                current, index, List.of(place(print, PrintArea.FRONT, 150, 150, 2.1, null)), null);
        add(ideas, "Logo + back print", "Small logo on the left chest, large on the back", PrintArea.BACK,
                current, index, List.of(place(print, PrintArea.FRONT, 182, 108, 0.55, null),
                        place(print, PrintArea.BACK, 150, 135, 2.2, null)), null);
        add(ideas, "Back only", "Clean front, the print large on the back", PrintArea.BACK,
                current, index, List.of(place(print, PrintArea.BACK, 150, 130, 2.4, null)), null);
        if (sleeves) {
            add(ideas, "Sleeve hit", "Small chest logo and the print on the sleeve", PrintArea.LEFT_SLEEVE,
                    current, index, List.of(place(print, PrintArea.FRONT, 182, 108, 0.5, null),
                            place(print, PrintArea.LEFT_SLEEVE, 56, 30, 0.6, null)), null);
        }
        add(ideas, "Repeat stack", "The print three times down the front", PrintArea.FRONT,
                current, index, List.of(place(print, PrintArea.FRONT, 150, 100, 0.75, null),
                        place(print, PrintArea.FRONT, 150, 150, 0.75, null),
                        place(print, PrintArea.FRONT, 150, 200, 0.75, null)), null);
        add(ideas, "Low corner", "Off-centre near the hem, a modern look", PrintArea.FRONT,
                current, index, List.of(place(print, PrintArea.FRONT, 120, 215, 0.9, null)), null);
        if (recolourable) {
            int shirt = current.getColorRgb();
            boolean lightShirt = luminance(shirt) > 0.5;
            int invertedShirt = lightShirt ? 0x1C1C1C : 0xF4F1EA;
            add(ideas, "Inverted", lightShirt ? "Dark shirt, light print" : "Light shirt, dark print", PrintArea.FRONT,
                    current, index, List.of(place(print, PrintArea.FRONT, 150, 150, 1.8, lightShirt ? 0xF4F1EA : 0x1E1E1E)),
                    invertedShirt);
            add(ideas, "Tonal", "Print in a deeper shade of the shirt colour", PrintArea.FRONT,
                    current, index, List.of(place(print, PrintArea.FRONT, 150, 150, 1.8, tonal(shirt))), null);
            int accent = luminance(shirt) > 0.6 ? VIOLET : (luminance(shirt) < 0.25 ? GOLD : PINK);
            add(ideas, "Accent colour", "Print in an eye-catching accent colour", PrintArea.FRONT,
                    current, index, List.of(place(print, PrintArea.FRONT, 150, 150, 1.8, accent)), null);
        }
        return ideas;
    }

    /** Builds one idea: the print is replaced by the given placements (and maybe a new shirt colour). */
    private void add(List<Idea> ideas, String name, String description, PrintArea side,
                     Shirt current, int index, List<Sticker> placements, Integer shirtColour) {
        Shirt design = current.copy();
        design.removeSticker(design.getStickers().get(index));
        int at = index;
        for (Sticker s : placements) {
            design.addSticker(Math.min(at++, design.getStickers().size()), s);
        }
        if (shirtColour != null) {
            design.setColorRgb(shirtColour);
        }
        if (validator.isValid(design)) {
            ideas.add(new Idea(name, description, design, side));
        }
    }

    /** A copy of the print in another place / size / ink (text keeps its font). */
    static Sticker place(Sticker original, PrintArea area, double x, double y, double scale, Integer ink) {
        Sticker s = original.placedAt(area, x, y, original instanceof TextSticker ? scale * 0.9 : scale);
        if (ink != null && s.getTintRgb() != null) {
            s.setTintRgb(ink);
        }
        return s;
    }

    private static double luminance(int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255;
    }

    /** A darker (or, on dark shirts, lighter) shade of the shirt colour. */
    private static int tonal(int rgb) {
        double f = luminance(rgb) > 0.35 ? 0.62 : 1.9;
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * f + (f > 1 ? 25 : 0)));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * f + (f > 1 ? 25 : 0)));
        int b = Math.min(255, (int) ((rgb & 0xFF) * f + (f > 1 ? 25 : 0)));
        return (r << 16) | (g << 8) | b;
    }
}
