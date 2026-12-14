package com.clothcraft.model;

/**
 * The parts of the shirt that can be printed on. Each area has its own flat
 * coordinate system (the sewing-pattern piece) and a rectangle in which the
 * centre of a print may be placed.
 * <ul>
 *     <li>FRONT and BACK use the shirt coordinates ({@link Shirt#WIDTH} x {@link Shirt#HEIGHT});</li>
 *     <li>the sleeves use the sleeve piece: x goes around the arm (0 ... {@link #SLEEVE_WIDTH}),
 *     y goes from the shoulder down ({@link #SLEEVE_SHORT_LENGTH} for a short sleeve).</li>
 *     <li>LABEL is the inside of the back below the neck (a printed "tagless" neck label),
 *     in back-piece coordinates as seen from the inside of the shirt.</li>
 * </ul>
 * "Left" and "right" mean the wearer's left and right.
 */
public enum PrintArea {
    FRONT("Front", Shirt.BODY_LEFT, Shirt.BODY_RIGHT, Shirt.BODY_TOP, Shirt.BODY_BOTTOM),
    BACK("Back", Shirt.BODY_LEFT, Shirt.BODY_RIGHT, 60, Shirt.BODY_BOTTOM),
    LEFT_SLEEVE("Left sleeve", 14, 98, 16, 52),
    RIGHT_SLEEVE("Right sleeve", 14, 98, 16, 52),
    LABEL("Inside label", 134, 166, 42, 66);

    /** The inside neck label piece: x 126 … 174, y 34 … 74 (about 15 × 12.5 cm). */
    public static final double LABEL_LEFT = 126, LABEL_TOP = 34, LABEL_WIDTH = 48, LABEL_HEIGHT = 40;

    /** Circumference of the sleeve piece in shirt units. */
    public static final double SLEEVE_WIDTH = 112;
    public static final double SLEEVE_SHORT_LENGTH = 64;
    public static final double SLEEVE_LONG_LENGTH = 196;

    private final String displayName;
    private final double minX, maxX, minY, maxY;

    PrintArea(String displayName, double minX, double maxX, double minY, double maxY) {
        this.displayName = displayName;
        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getMinX() {
        return minX;
    }

    public double getMaxX() {
        return maxX;
    }

    public double getMinY() {
        return minY;
    }

    public double getMaxY() {
        return maxY;
    }

    public boolean isSleeve() {
        return this == LEFT_SLEEVE || this == RIGHT_SLEEVE;
    }

    /** Where a new print is placed: the chest for the front, between the shoulders for the back. */
    public double defaultX() {
        return (minX + maxX) / 2;
    }

    public double defaultY() {
        return switch (this) {
            case FRONT -> 150;
            case BACK -> 120;
            case LABEL -> 50;
            default -> 30;
        };
    }

    /** True for the front and back: prints there can wrap around the side seams onto the other piece. */
    public boolean isBody() {
        return this == FRONT || this == BACK;
    }

    /** The other body piece (front ↔ back), or this area for sleeves. */
    public PrintArea opposite() {
        return switch (this) {
            case FRONT -> BACK;
            case BACK -> FRONT;
            default -> this;
        };
    }

    /** Width a print may fill with "fit to print area" (the usual print width, not up to the seams). */
    public double fitWidth() {
        return isBody() ? 110 : maxX - minX;
    }

    /** Default scale of a new graphic in this area (sleeves are small). */
    public double defaultScale() {
        if (this == LABEL) {
            return 0.45;
        }
        return isSleeve() ? 0.6 : 1.0;
    }

    public boolean contains(double x, double y) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
