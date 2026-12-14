package com.clothcraft.service;

import com.clothcraft.exception.InvalidMeasurementException;
import com.clothcraft.model.Size;

import java.util.HashMap;
import java.util.Map;

/**
 * Suggests a shirt size from three body measurements with a simple rule-based
 * formula (this is not artificial intelligence).
 * <p>
 * The size table gives, for every size, the largest height, weight and shoulder width
 * that still fits it. Each measurement is looked up separately, which gives three
 * size indexes (0 = S ... 4 = XXL). The shoulder width matters most for a shirt, so
 * the final index is the weighted average
 * <pre>  0.5 * shoulder + 0.3 * weight + 0.2 * height</pre>
 * rounded to the nearest whole size.
 */
public class SizeRecommender {

    public static final double MIN_HEIGHT = 140, MAX_HEIGHT = 220;   // cm
    public static final double MIN_WEIGHT = 35, MAX_WEIGHT = 200;    // kg
    public static final double MIN_SHOULDER = 30, MAX_SHOULDER = 65; // cm

    private static final int HEIGHT = 0, WEIGHT = 1, SHOULDER = 2;

    /** size -> {max height, max weight, max shoulder width}; XXL has no upper limit. */
    private final Map<Size, double[]> sizeTable = new HashMap<>();

    public SizeRecommender() {
        sizeTable.put(Size.S, new double[]{165, 60, 42});
        sizeTable.put(Size.M, new double[]{175, 72, 45});
        sizeTable.put(Size.L, new double[]{185, 85, 48});
        sizeTable.put(Size.XL, new double[]{195, 100, 51});
        sizeTable.put(Size.XXL, new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE});
    }

    /**
     * @param heightCm   body height in centimetres (140-220)
     * @param weightKg   body weight in kilograms (35-200)
     * @param shoulderCm shoulder width in centimetres (30-65)
     * @return the suggested size
     * @throws InvalidMeasurementException if a value is out of range
     */
    public Size recommend(double heightCm, double weightKg, double shoulderCm)
            throws InvalidMeasurementException {
        check("Height", heightCm, MIN_HEIGHT, MAX_HEIGHT, "cm");
        check("Weight", weightKg, MIN_WEIGHT, MAX_WEIGHT, "kg");
        check("Shoulder width", shoulderCm, MIN_SHOULDER, MAX_SHOULDER, "cm");

        int h = indexFor(HEIGHT, heightCm);
        int w = indexFor(WEIGHT, weightKg);
        int s = indexFor(SHOULDER, shoulderCm);
        double weighted = 0.5 * s + 0.3 * w + 0.2 * h;
        return Size.fromIndex((int) Math.round(weighted));
    }

    /**
     * Same as {@link #recommend(double, double, double)} but takes the raw text typed
     * into the form, so missing or non-numeric input is also reported.
     */
    public Size recommend(String height, String weight, String shoulder)
            throws InvalidMeasurementException {
        return recommend(parse("Height", height), parse("Weight", weight),
                parse("Shoulder width", shoulder));
    }

    /** Index of the smallest size whose limit for this measurement is not exceeded. */
    private int indexFor(int column, double value) {
        for (Size size : Size.values()) {
            if (value <= sizeTable.get(size)[column]) {
                return size.ordinal();
            }
        }
        return Size.values().length - 1;
    }

    private static void check(String name, double value, double min, double max, String unit)
            throws InvalidMeasurementException {
        if (Double.isNaN(value) || value < min || value > max) {
            throw new InvalidMeasurementException(String.format(
                    "%s must be between %.0f and %.0f %s.", name, min, max, unit));
        }
    }

    private static double parse(String name, String text) throws InvalidMeasurementException {
        if (text == null || text.isBlank()) {
            throw new InvalidMeasurementException(name + " is missing.");
        }
        try {
            return Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new InvalidMeasurementException(name + " must be a number.");
        }
    }
}
