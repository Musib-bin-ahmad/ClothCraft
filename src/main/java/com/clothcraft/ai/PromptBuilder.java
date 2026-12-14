package com.clothcraft.ai;

/**
 * Turns what the customer says ("a tiger wearing sunglasses, summer vibe") into a detailed
 * prompt for an image AI that produces a print-ready T-shirt graphic: one centred design on
 * a plain white background (easy to cut out), in the chosen style and colours.
 */
public class PromptBuilder {

    /** Art styles the customer can pick. */
    public enum Style {
        VECTOR("Clean vector", "flat vector illustration with bold clean shapes and smooth outlines"),
        STREETWEAR("Streetwear", "bold streetwear graphic, high contrast, urban, slightly gritty"),
        VINTAGE("Vintage badge", "retro vintage badge design with a subtle screen-print texture"),
        LINE_ART("Minimal line art", "minimal single-weight line art, elegant, lots of negative space"),
        RETRO_80S("80s retro", "1980s synthwave retro style with sunset colours and neon glow"),
        TATTOO("Tattoo flash", "traditional tattoo flash style with bold black outlines"),
        ANIME("Anime", "anime illustration style with cel shading and crisp ink lines"),
        WATERCOLOR("Watercolour", "soft watercolour painting with clean, well-defined edges");

        private final String label;
        private final String description;

        Style(String label, String description) {
            this.label = label;
            this.description = description;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** How many colours the print may have. */
    public enum Palette {
        FULL("Full colour", "vibrant full colour"),
        FEW("2-3 colours", "a limited palette of 2 to 3 flat colours, suitable for screen printing"),
        ONE("One colour (recolourable)", "a single solid black colour only, no shading, so it can be printed in any ink colour"),
        BLACK_WHITE("Black & white", "black and white with grey shading");

        private final String label;
        private final String description;

        Palette(String label, String description) {
            this.label = label;
            this.description = description;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * @param idea         what the customer wants, in their own words (required)
     * @param style        art style
     * @param palette      colours
     * @param textOnShirt  words that must appear in the design, or empty for none
     * @param shirtColour  name of the shirt colour, e.g. "black", used for contrast advice (may be empty)
     */
    public String build(String idea, Style style, Palette palette, String textOnShirt, String shirtColour) {
        if (idea == null || idea.isBlank()) {
            throw new IllegalArgumentException("Describe what the design should show");
        }
        StringBuilder p = new StringBuilder();
        p.append("Create a print-ready T-shirt graphic: ").append(clean(idea)).append(". ");
        p.append("Style: ").append(style.getDescription()).append(". ");
        p.append("Colours: ").append(palette.getDescription()).append(". ");
        if (textOnShirt != null && !textOnShirt.isBlank()) {
            p.append("Include the text \"").append(clean(textOnShirt))
                    .append("\" in bold, clearly readable lettering, spelled exactly like that. ");
        } else {
            p.append("No text, no letters, no words, no logos. ");
        }
        if (shirtColour != null && !shirtColour.isBlank() && palette != Palette.ONE) {
            p.append("The design will be printed on a ").append(clean(shirtColour))
                    .append(" shirt, so choose colours that stand out on it. ");
        }
        p.append("One single centred design, isolated on a plain solid white background, ")
                .append("no T-shirt, no mockup, no person wearing it, no frame, no shadow, ")
                .append("sharp clean edges, high resolution, square format.");
        return p.toString();
    }

    private static String clean(String s) {
        return s.trim().replaceAll("\\s+", " ").replace("\"", "'");
    }
}
