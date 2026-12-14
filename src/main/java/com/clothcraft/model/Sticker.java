package com.clothcraft.model;

import java.io.Serial;
import java.io.Serializable;

/**
 * A graphic placed on the shirt. The sticker only stores where the image comes from,
 * where its center is and how much it is scaled; the image itself is loaded by the GUI.
 * <p>
 * Every sticker belongs to a {@link PrintArea} (front, back or one of the sleeves).
 * Its position is in the flat coordinate system of that area, so it does not depend
 * on the size of the window, and the center is always kept inside the printable area.
 * <p>
 * equals() is intentionally not overridden: two stickers with the same image at the
 * same position are still two different stickers.
 */
public class Sticker implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final double MIN_SCALE = 0.3;
    public static final double MAX_SCALE = 3.0;
    /** Width of a sticker at scale 1.0, in shirt coordinates. */
    public static final double BASE_WIDTH = 60.0;

    private final String imagePath;
    /** Not final only because designs saved by older versions have no area (read as FRONT). */
    private PrintArea area;
    private double x;
    private double y;
    private double scale;
    /** Ink color for one-color graphics (RGB), or null to keep the image's own colors. */
    private Integer tintRgb;
    // Rotation and mirroring (wrapper types: designs saved by older versions read them as null = none).
    private Double rotation;
    private Boolean flipH;
    private Boolean flipV;
    /** Opacity in percent (null = 100) and whether the print may wrap round the side seams (null = yes). */
    private Integer opacity;
    private Boolean noWrap;
    /** Height stretch: 1 = natural proportions, 2 = twice as tall for the same width (null = 1). */
    private Double stretch;

    public Sticker(String imagePath, PrintArea area, double x, double y, double scale) {
        if (imagePath == null || imagePath.isBlank()) {
            throw new IllegalArgumentException("Sticker image path must not be empty");
        }
        if (area == null) {
            throw new IllegalArgumentException("Print area must not be null");
        }
        this.imagePath = imagePath;
        this.area = area;
        setPosition(x, y);
        setScale(scale);
    }

    /** A sticker on the front of the shirt. */
    public Sticker(String imagePath, double x, double y, double scale) {
        this(imagePath, PrintArea.FRONT, x, y, scale);
    }

    /** A sticker at the default place of the given area. */
    public Sticker(String imagePath, PrintArea area) {
        this(imagePath, area, area.defaultX(), area.defaultY(), area.defaultScale());
    }

    /** A sticker in the middle of the chest with scale 1. */
    public Sticker(String imagePath) {
        this(imagePath, PrintArea.FRONT);
    }

    public String getImagePath() {
        return imagePath;
    }

    public PrintArea getArea() {
        return area == null ? PrintArea.FRONT : area;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getScale() {
        return scale;
    }

    /** The ink color, or null if the image keeps its original colors. */
    public Integer getTintRgb() {
        return tintRgb;
    }

    public void setTintRgb(Integer tintRgb) {
        this.tintRgb = tintRgb == null ? null : tintRgb & 0xFFFFFF;
    }

    /** Rotation in degrees, clockwise, in (-180, 180]. */
    public double getRotation() {
        return rotation == null ? 0 : rotation;
    }

    public void setRotation(double degrees) {
        double d = degrees % 360;
        if (d > 180) {
            d -= 360;
        } else if (d <= -180) {
            d += 360;
        }
        this.rotation = Math.abs(d) < 1e-9 ? null : d;
    }

    /** True if the print is mirrored left-right. */
    public boolean isFlippedH() {
        return flipH != null && flipH;
    }

    public void setFlippedH(boolean flipped) {
        this.flipH = flipped ? Boolean.TRUE : null;
    }

    /** True if the print is mirrored top-bottom. */
    public boolean isFlippedV() {
        return flipV != null && flipV;
    }

    public void setFlippedV(boolean flipped) {
        this.flipV = flipped ? Boolean.TRUE : null;
    }

    /** Opacity in percent, 5 … 100. */
    public int getOpacity() {
        return opacity == null ? 100 : opacity;
    }

    public void setOpacity(int percent) {
        int p = Math.max(5, Math.min(100, percent));
        this.opacity = p == 100 ? null : p;
    }

    /** True if a front / back print continues round the side seams (the default). */
    public boolean isWrapAllowed() {
        return noWrap == null || !noWrap;
    }

    public void setWrapAllowed(boolean allowed) {
        this.noWrap = allowed ? null : Boolean.TRUE;
    }

    /** How much taller (&gt; 1) or flatter (&lt; 1) the print is than its natural proportions. */
    public double getStretch() {
        return stretch == null ? 1 : stretch;
    }

    public void setStretch(double s) {
        double v = Math.max(MIN_STRETCH, Math.min(MAX_STRETCH, s));
        this.stretch = Math.abs(v - 1) < 1e-6 ? null : v;
    }

    public static final double MIN_STRETCH = 0.2, MAX_STRETCH = 5.0;

    /** True if the print is rotated, mirrored or stretched. */
    public boolean isTransformed() {
        return getRotation() != 0 || isFlippedH() || isFlippedV() || getStretch() != 1;
    }

    /** Copies ink, rotation and mirroring to another print. */
    public void copyLookTo(Sticker other) {
        other.setTintRgb(tintRgb);
        other.setRotation(getRotation());
        other.setFlippedH(isFlippedH());
        other.setFlippedV(isFlippedV());
        other.setOpacity(getOpacity());
        other.setStretch(getStretch());
        other.setWrapAllowed(isWrapAllowed());
    }

    /** Name shown in the layer list, e.g. "sunset" for ".../sunset.png". */
    public String getDisplayName() {
        String name = imagePath.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        name = dot > 0 ? name.substring(0, dot) : name;
        // files saved by ClothCraft end with a time stamp ("logo-1796045451186"): not shown
        String shortName = name.replaceAll("-\\d{10,}$", "");
        return shortName.isEmpty() ? name : shortName;
    }

    /** Moves the center of the sticker; the position is limited to its print area. */
    public final void setPosition(double x, double y) {
        PrintArea a = getArea();
        this.x = clamp(x, a.getMinX(), a.getMaxX());
        this.y = clamp(y, a.getMinY(), a.getMaxY());
    }

    /**
     * Moves the print like {@link #setPosition}, but a front or back print whose centre is
     * pushed past a side seam continues on the other piece (it is moved to that area with
     * the matching coordinates, see {@link SideSeam}). Sleeve prints are only clamped.
     */
    public final void setPositionWrapping(double x, double y) {
        PrintArea a = getArea();
        if (a.isBody() && isWrapAllowed() && SideSeam.isBeyondSeam(x, y)) {
            this.area = a.opposite();
            setPosition(SideSeam.toOtherPiece(x, y), y);
        } else {
            setPosition(x, y);
        }
    }

    /** Moves the print onto another piece (used by undo / redo of wrapping moves). */
    public final void moveTo(PrintArea newArea, double x, double y) {
        if (newArea == null) {
            throw new IllegalArgumentException("Print area must not be null");
        }
        this.area = newArea;
        setPosition(x, y);
    }

    /** Changes the scale; it is limited to [MIN_SCALE, MAX_SCALE]. */
    public final void setScale(double scale) {
        this.scale = clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    /** A copy that looks the same (ink, rotation, mirroring, font) but sits somewhere else. */
    public Sticker placedAt(PrintArea area, double x, double y, double scale) {
        Sticker c = new Sticker(imagePath, area, x, y, scale);
        copyLookTo(c);
        return c;
    }

    /** A copy of this sticker; subclasses return a copy of their own type. */
    public Sticker copy() {
        Sticker copy = new Sticker(imagePath, getArea(), x, y, scale);
        copyLookTo(copy);
        return copy;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public String toString() {
        return String.format("Sticker[%s on %s at (%.0f, %.0f) x%.2f]", imagePath, getArea(), x, y, scale);
    }
}
