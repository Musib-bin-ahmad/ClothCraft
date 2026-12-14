package com.clothcraft.service;

/**
 * Checks if an image has enough pixels for the size it will be printed at, like the
 * "print quality" badge of print-on-demand editors. Printers usually want about 150 DPI
 * (dots per inch) or more; below 100 DPI a print looks blurry or pixelated.
 */
public final class PrintQuality {

    public static final double CM_PER_INCH = 2.54;

    /** Quality grades, from best to worst. */
    public enum Grade {
        GREAT("Great", 0x22C55E), GOOD("Good", 0x84CC16), OK("OK", 0xF59E0B), LOW("Low – may look blurry", 0xEF4444);

        private final String label;
        private final int rgb;

        Grade(String label, int rgb) {
            this.label = label;
            this.rgb = rgb;
        }

        public String getLabel() {
            return label;
        }

        /** A colour for the badge (green ... red). */
        public int getRgb() {
            return rgb;
        }
    }

    private PrintQuality() {
    }

    /**
     * @param pixels      width of the image in pixels
     * @param printedCm   width it is printed at, in centimetres
     * @return dots per inch (0 if the size is unknown)
     */
    public static double dpi(int pixels, double printedCm) {
        if (pixels <= 0 || printedCm <= 0) {
            return 0;
        }
        return pixels / (printedCm / CM_PER_INCH);
    }

    public static Grade grade(double dpi) {
        if (dpi >= 200) {
            return Grade.GREAT;
        }
        if (dpi >= 150) {
            return Grade.GOOD;
        }
        if (dpi >= 100) {
            return Grade.OK;
        }
        return Grade.LOW;
    }

    /** The largest width (cm) the image can be printed at and still be "Good" (150 DPI). */
    public static double maxGoodWidthCm(int pixels) {
        return pixels / 150.0 * CM_PER_INCH;
    }
}
