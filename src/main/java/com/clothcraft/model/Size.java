package com.clothcraft.model;

/**
 * Shirt sizes from smallest to largest. The declaration order matters:
 * the size recommender relies on {@link #ordinal()} to go from small to large.
 */
public enum Size {
    S, M, L, XL, XXL;

    /** Returns the size at the given index, clamped to the valid range. */
    public static Size fromIndex(int index) {
        Size[] all = values();
        int clamped = Math.max(0, Math.min(all.length - 1, index));
        return all[clamped];
    }
}
