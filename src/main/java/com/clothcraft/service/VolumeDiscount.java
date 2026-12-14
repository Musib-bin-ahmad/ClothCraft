package com.clothcraft.service;

/**
 * Bulk discounts for bigger orders (team shirts, events), like most print shops offer.
 * The discount depends on the total number of shirts in the cart:
 * <pre>
 *   10+ shirts:  5 %     25+ shirts: 10 %     50+ shirts: 15 %     100+ shirts: 20 %
 * </pre>
 */
public final class VolumeDiscount {

    /** Minimum quantities and their discount rates, from the biggest tier down. */
    private static final int[] FROM = {100, 50, 25, 10};
    private static final double[] RATE = {0.20, 0.15, 0.10, 0.05};

    private VolumeDiscount() {
    }

    /** The discount rate (0 … 0.2) for a total quantity. */
    public static double rate(int quantity) {
        for (int i = 0; i < FROM.length; i++) {
            if (quantity >= FROM[i]) {
                return RATE[i];
            }
        }
        return 0;
    }

    /** The money saved on a subtotal, rounded to cents. */
    public static double discount(double subtotal, int quantity) {
        return PriceCalculator.round(subtotal * rate(quantity));
    }

    /** How many more shirts give the next bigger discount, or 0 if the biggest tier is reached. */
    public static int moreForNextTier(int quantity) {
        for (int i = FROM.length - 1; i >= 0; i--) {
            if (quantity < FROM[i]) {
                return FROM[i] - quantity;
            }
        }
        return 0;
    }

    /** The rate of the next tier (e.g. 0.10), or 0 if there is none. */
    public static double nextRate(int quantity) {
        int more = moreForNextTier(quantity);
        return more == 0 ? 0 : rate(quantity + more);
    }

    /** E.g. "Add 3 more shirts to save 10 %", or null at the top tier. */
    public static String hint(int quantity) {
        int more = moreForNextTier(quantity);
        if (more == 0) {
            return null;
        }
        return "Add " + more + " more shirt" + (more == 1 ? "" : "s") + " to save "
                + Math.round(nextRate(quantity) * 100) + " %";
    }
}
