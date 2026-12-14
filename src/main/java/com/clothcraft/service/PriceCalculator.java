package com.clothcraft.service;

import com.clothcraft.model.Priceable;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Calculates the price of a shirt design:
 * <pre>
 *   price = (BASE_PRICE + collar + sleeves + pocket) * fabric multiplier * size factor
 *           + number of stickers * STICKER_PRICE
 *           + COLOR_BLOCK_PRICE if sleeves, collar, cuffs or hem have their own colour
 * </pre>
 * The result is rounded to cents.
 */
public class PriceCalculator {

    public static final double BASE_PRICE = 12.0;
    public static final double STICKER_PRICE = 2.5;
    /** Extra for colour blocking (sleeves, collar, cuffs or hem in another colour). */
    public static final double COLOR_BLOCK_PRICE = 2.0;

    /** Larger sizes need more fabric: size -> price factor. */
    private final Map<Size, Double> sizeFactors = new HashMap<>();

    public PriceCalculator() {
        sizeFactors.put(Size.S, 1.0);
        sizeFactors.put(Size.M, 1.0);
        sizeFactors.put(Size.L, 1.0);
        sizeFactors.put(Size.XL, 1.1);
        sizeFactors.put(Size.XXL, 1.2);
    }

    public double getSizeFactor(Size size) {
        return sizeFactors.getOrDefault(size, 1.0);
    }

    public double calculate(Shirt shirt) {
        if (shirt == null) {
            throw new IllegalArgumentException("shirt must not be null");
        }
        double options = BASE_PRICE
                + shirt.getCollar().getExtraPrice()
                + shirt.getSleeves().getExtraPrice()
                + shirt.getPocket().getExtraPrice();
        double garment = options * shirt.getFabric().getPriceMultiplier() * getSizeFactor(shirt.getSize());
        double stickers = shirt.getStickers().size() * STICKER_PRICE;
        double blocking = shirt.isColorBlocked() ? COLOR_BLOCK_PRICE : 0;
        return round(garment + stickers + blocking);
    }

    /** Sum of the prices of several items (cart lines, orders, ...). */
    public static double total(Collection<? extends Priceable> items) {
        double sum = 0;
        for (Priceable p : items) {
            sum += p.getPrice();
        }
        return round(sum);
    }

    public static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** Formats a price for display, e.g. "€23.40". */
    public static String format(double price) {
        return String.format(Locale.ROOT, "€%.2f", price);
    }
}
