package com.clothcraft.model;

/**
 * Pocket layouts. "Left chest" means the wearer's left side.
 */
public enum PocketOption {
    NONE("None", 0.0),
    LEFT_CHEST("Left chest", 1.5),
    BOTH("Both", 3.0);

    private final String displayName;
    private final double extraPrice;

    PocketOption(String displayName, double extraPrice) {
        this.displayName = displayName;
        this.extraPrice = extraPrice;
    }

    public String getDisplayName() {
        return displayName;
    }

    public double getExtraPrice() {
        return extraPrice;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
