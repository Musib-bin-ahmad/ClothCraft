package com.clothcraft.model;

/**
 * The sleeve lengths a shirt can have. Longer sleeves use more fabric and cost more.
 */
public enum SleeveType {
    SLEEVELESS("Sleeveless", 0.0),
    SHORT("Short", 2.0),
    LONG("Long", 4.0);

    private final String displayName;
    private final double extraPrice;

    SleeveType(String displayName, double extraPrice) {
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
