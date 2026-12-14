package com.clothcraft.model;

import com.clothcraft.fabric.Fabric;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Common base class of every garment. ClothCraft only has one garment type (Shirt),
 * but the properties every garment shares (fabric, color, size) live here so that
 * new garment types could be added later.
 * <p>
 * The color is stored as an RGB integer instead of java.awt.Color so the model
 * does not depend on any GUI class.
 */
public abstract class ClothingItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Fabric fabric;
    private int colorRgb;
    private Size size;

    protected ClothingItem(Fabric fabric, int colorRgb, Size size) {
        this.fabric = fabric;
        this.colorRgb = colorRgb & 0xFFFFFF;
        this.size = size;
    }

    /** A short human readable name of the garment type, e.g. "Shirt". */
    public abstract String getTypeName();

    /** A one-line description of the garment with all its options. */
    public abstract String getDescription();

    public Fabric getFabric() {
        return fabric;
    }

    public void setFabric(Fabric fabric) {
        this.fabric = Objects.requireNonNull(fabric, "fabric");
    }

    public int getColorRgb() {
        return colorRgb;
    }

    public void setColorRgb(int colorRgb) {
        this.colorRgb = colorRgb & 0xFFFFFF;
    }

    /** The color as a hex string such as "#1E90FF". */
    public String getColorHex() {
        return String.format("#%06X", colorRgb);
    }

    public Size getSize() {
        return size;
    }

    public void setSize(Size size) {
        this.size = Objects.requireNonNull(size, "size");
    }
}
