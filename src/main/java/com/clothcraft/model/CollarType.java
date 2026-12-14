package com.clothcraft.model;

/**
 * The collar styles a shirt can have. Each style adds a fixed amount to the base price.
 */
public enum CollarType {
    NONE("No collar", 0.0),
    ROUND("Round", 1.0),
    V_NECK("V-neck", 1.5),
    POLO("Polo", 3.0);

    private final String displayName;
    private final double extraPrice;

    CollarType(String displayName, double extraPrice) {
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
