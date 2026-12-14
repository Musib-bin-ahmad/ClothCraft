package com.clothcraft.model;

/**
 * Parts of the shirt that can have their own colour (colour blocking, like Nike By You).
 * If a zone has no colour of its own it follows the body colour (cuffs follow the sleeves).
 */
public enum ColorZone {
    SLEEVES("Sleeves"),
    COLLAR("Collar / neck rib"),
    CUFFS("Cuffs"),
    HEM("Bottom hem strip");

    private final String displayName;

    ColorZone(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
