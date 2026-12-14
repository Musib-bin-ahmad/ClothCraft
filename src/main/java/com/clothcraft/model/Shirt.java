package com.clothcraft.model;

import com.clothcraft.fabric.Fabric;

import java.io.Serial;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A customizable shirt. Shirts are normally created with
 * {@link com.clothcraft.builder.ShirtBuilder}, which checks that the combination is valid.
 * Later changes are made by command objects so they can be undone.
 */
public class Shirt extends ClothingItem {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Size of the shirt's own coordinate system used for drawing and sticker positions. */
    public static final double WIDTH = 300;
    public static final double HEIGHT = 290;

    /**
     * The area where print centers may be placed on the front and back (see {@link PrintArea}):
     * up to the side seams, so a print can sit half on the front and half on the back.
     */
    public static final double BODY_LEFT = 70;
    public static final double BODY_RIGHT = 230;
    public static final double BODY_TOP = 80;
    public static final double BODY_BOTTOM = 245;

    private CollarType collar;
    private SleeveType sleeves;
    private PocketOption pocket;
    private final List<Sticker> stickers = new ArrayList<>();
    /** Colour blocking (see {@link ColorZone}); null = no own colour. trimRgb is the collar (name kept for old files). */
    private Integer sleeveRgb;
    private Integer trimRgb;
    private Integer cuffRgb;
    private Integer hemRgb;

    public Shirt(CollarType collar, SleeveType sleeves, Fabric fabric, int colorRgb,
                 PocketOption pocket, Size size) {
        super(fabric, colorRgb, size);
        this.collar = collar;
        this.sleeves = sleeves;
        this.pocket = pocket;
    }

    @Override
    public String getTypeName() {
        return "Shirt";
    }

    @Override
    public String getDescription() {
        String fabricName = getFabric() == null ? "?" : getFabric().getName();
        return String.format("%s, %s collar, %s sleeves, %s, %s, pockets: %s, size %s, %d sticker(s)",
                getTypeName(), collar, sleeves, fabricName, getColorHex(), pocket, getSize(),
                stickers.size());
    }

    public CollarType getCollar() {
        return collar;
    }

    public void setCollar(CollarType collar) {
        this.collar = Objects.requireNonNull(collar, "collar");
    }

    public SleeveType getSleeves() {
        return sleeves;
    }

    public void setSleeves(SleeveType sleeves) {
        this.sleeves = Objects.requireNonNull(sleeves, "sleeves");
    }

    public PocketOption getPocket() {
        return pocket;
    }

    public void setPocket(PocketOption pocket) {
        this.pocket = Objects.requireNonNull(pocket, "pocket");
    }

    /** The colour a zone is shown in: its own colour, or the body colour (cuffs: the sleeve colour). */
    public int getZoneColorRgb(ColorZone zone) {
        Integer own = getZoneColorOverride(zone);
        if (own != null) {
            return own;
        }
        return zone == ColorZone.CUFFS ? getZoneColorRgb(ColorZone.SLEEVES) : getColorRgb();
    }

    /** The zone's own colour, or null if it follows the body. */
    public Integer getZoneColorOverride(ColorZone zone) {
        return switch (zone) {
            case SLEEVES -> sleeveRgb;
            case COLLAR -> trimRgb;
            case CUFFS -> cuffRgb;
            case HEM -> hemRgb;
        };
    }

    /** Gives a zone its own colour, or null to follow the body again. */
    public void setZoneColor(ColorZone zone, Integer rgb) {
        Integer v = rgb == null ? null : rgb & 0xFFFFFF;
        switch (zone) {
            case SLEEVES -> sleeveRgb = v;
            case COLLAR -> trimRgb = v;
            case CUFFS -> cuffRgb = v;
            case HEM -> hemRgb = v;
        }
    }

    /** Colour of the sleeves. */
    public int getSleeveColorRgb() {
        return getZoneColorRgb(ColorZone.SLEEVES);
    }

    /** True if any zone has its own colour. */
    public boolean isColorBlocked() {
        for (ColorZone z : ColorZone.values()) {
            if (getZoneColorOverride(z) != null) {
                return true;
            }
        }
        return false;
    }

    /** A read-only view of the stickers, in drawing order (last one is on top). */
    public List<Sticker> getStickers() {
        return Collections.unmodifiableList(stickers);
    }

    /** The stickers of one print area, in drawing order. */
    public List<Sticker> getStickers(PrintArea area) {
        List<Sticker> result = new ArrayList<>();
        for (Sticker s : stickers) {
            if (s.getArea() == area) {
                result.add(s);
            }
        }
        return result;
    }

    public void addSticker(Sticker sticker) {
        stickers.add(Objects.requireNonNull(sticker, "sticker"));
    }

    public void addSticker(int index, Sticker sticker) {
        stickers.add(index, Objects.requireNonNull(sticker, "sticker"));
    }

    /** Removes the sticker and returns its former index, or -1 if it was not on the shirt. */
    public int removeSticker(Sticker sticker) {
        int index = stickers.indexOf(sticker);
        if (index >= 0) {
            stickers.remove(index);
        }
        return index;
    }

    /** A compact summary for tables, e.g. "Polo / Short / Linen / L / 2 stickers". */
    public String getShortDescription() {
        String fabricName = getFabric() == null ? "?" : getFabric().getName();
        return String.format("%s / %s / %s / %s / %s / %d sticker(s)",
                collar, sleeves, fabricName, getColorHex(), getSize(), stickers.size());
    }

    /** Moves a sticker to another position in the drawing order (0 = bottom layer). */
    public void moveSticker(Sticker sticker, int newIndex) {
        int index = stickers.indexOf(sticker);
        if (index < 0) {
            throw new IllegalArgumentException("The sticker is not on this shirt");
        }
        int target = Math.max(0, Math.min(stickers.size() - 1, newIndex));
        stickers.remove(index);
        stickers.add(target, sticker);
    }

    /** Returns a deep copy: changing the copy (or its stickers) never changes this shirt. */
    public Shirt copy() {
        Shirt copy = new Shirt(collar, sleeves, getFabric(), getColorRgb(), pocket, getSize());
        copy.sleeveRgb = sleeveRgb;
        copy.trimRgb = trimRgb;
        copy.cuffRgb = cuffRgb;
        copy.hemRgb = hemRgb;
        for (Sticker s : stickers) {
            copy.addSticker(s.copy());
        }
        return copy;
    }

    @Override
    public String toString() {
        return getDescription();
    }
}
