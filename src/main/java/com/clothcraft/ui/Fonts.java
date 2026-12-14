package com.clothcraft.ui;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fonts for text layers. ClothCraft ships its own fonts (in resources/fonts, listed in
 * fonts/index.txt) so that Urdu / Arabic calligraphy styles – Nastaliq, Naskh, Kufi,
 * Ruqaa – and a few display fonts look the same on every computer. They are registered
 * once with the {@link GraphicsEnvironment}, so {@code new Font(family, …)} finds them.
 * <p>
 * Text layers store the <b>family name</b> of their font.
 */
public final class Fonts {

    /** A font in the list: what the user sees, the family name stored in the text layer and its group. */
    public record Choice(String label, String family, String group) {
        @Override
        public String toString() {
            return label;
        }
    }

    /** The default bold block font (stored as null in the text layer). */
    public static final String DEFAULT_LABEL = "Default (bold block)";

    private static final Map<String, Choice> BUNDLED = new LinkedHashMap<>();
    private static boolean registered;

    private Fonts() {
    }

    /** Registers the bundled fonts (only the first call does something). */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        try (InputStream index = Fonts.class.getResourceAsStream("/fonts/index.txt")) {
            if (index == null) {
                return;
            }
            BufferedReader in = new BufferedReader(new InputStreamReader(index, StandardCharsets.UTF_8));
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                String[] p = line.split("\\|");
                if (p.length < 3) {
                    continue;
                }
                try (InputStream ttf = Fonts.class.getResourceAsStream("/fonts/" + p[0].trim())) {
                    if (ttf == null) {
                        continue;
                    }
                    Font font = Font.createFont(Font.TRUETYPE_FONT, ttf);
                    try {
                        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
                    } catch (RuntimeException e) {
                        // headless or restricted: the font can still be used through createFont below
                    }
                    LOADED.put(font.getFamily(), font);
                    BUNDLED.put(font.getFamily(), new Choice(p[1].trim(), font.getFamily(), p[2].trim()));
                } catch (IOException | FontFormatException e) {
                    // a broken font file is simply left out of the list
                }
            }
        } catch (IOException e) {
            // no bundled fonts
        }
    }

    private static final Map<String, Font> LOADED = new LinkedHashMap<>();

    /** A font of the given family, style and size; bundled fonts are always found. */
    public static Font font(String family, int style, float size) {
        register();
        Font loaded = LOADED.get(family);
        if (loaded != null) {
            // bundled fonts have one weight; bold / italic are applied synthetically by Java2D
            return loaded.deriveFont(style, size);
        }
        return new Font(family, style, Math.round(size));
    }

    /** True if the family is one of the bundled Urdu / Arabic fonts. */
    public static boolean isArabicScript(String family) {
        register();
        Choice c = BUNDLED.get(family);
        return c != null && c.group().startsWith("Urdu");
    }

    /** All choices for a font list: the default, the bundled fonts, then useful system fonts. */
    public static List<Choice> choices() {
        register();
        List<Choice> list = new ArrayList<>();
        list.add(new Choice(DEFAULT_LABEL, null, "Default"));
        list.addAll(BUNDLED.values());
        List<String> installed;
        try {
            installed = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        } catch (RuntimeException e) {
            installed = Collections.emptyList();
        }
        String[] wanted = {"Impact", "Arial Black", "Arial", "Bahnschrift", "Georgia", "Times New Roman",
                "Courier New", "Comic Sans MS", "Segoe Script", "Trebuchet MS", "Verdana",
                "Urdu Typesetting", "Arabic Typesetting", "Traditional Arabic", "Sakkal Majalla"};
        for (String w : wanted) {
            if (installed.contains(w) && !BUNDLED.containsKey(w)) {
                list.add(new Choice(w, w, "System"));
            }
        }
        for (String logical : new String[]{"Serif", "SansSerif", "Monospaced"}) {
            list.add(new Choice(logical, logical, "System"));
        }
        return list;
    }

    /** The choice that stores this family (or the default choice). */
    public static Choice choiceFor(String family) {
        for (Choice c : choices()) {
            if (family == null ? c.family() == null : family.equals(c.family())) {
                return c;
            }
        }
        return family == null ? choices().get(0) : new Choice(family, family, "System");
    }
}
