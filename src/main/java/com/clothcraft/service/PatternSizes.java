package com.clothcraft.service;

import com.clothcraft.model.Size;

import java.util.HashMap;
import java.util.Map;

/**
 * Real measurements (in centimetres) of the sewing-pattern pieces for every size.
 * The pattern view shows these values, and they are used to tell the user how
 * large a graphic will be printed.
 */
public class PatternSizes {

    /** Width of the front piece in shirt coordinates (from the left to the right side seam). */
    public static final double FRONT_WIDTH_UNITS = 160;

    private static final int FRONT_WIDTH = 0, LENGTH = 1, SHORT_SLEEVE = 2, LONG_SLEEVE = 3,
            SLEEVE_WIDTH = 4, NECK = 5;

    /** size -> {front width, body length, short sleeve, long sleeve, sleeve width, neck opening}. */
    private final Map<Size, double[]> table = new HashMap<>();

    public PatternSizes() {
        table.put(Size.S, new double[]{48, 69, 19, 60, 34, 40});
        table.put(Size.M, new double[]{51, 71, 20, 62, 36, 42});
        table.put(Size.L, new double[]{54, 73, 21, 64, 38, 44});
        table.put(Size.XL, new double[]{57, 75, 22, 65, 40, 46});
        table.put(Size.XXL, new double[]{60, 77, 23, 66, 42, 48});
    }

    public double frontWidth(Size size) {
        return table.get(size)[FRONT_WIDTH];
    }

    public double bodyLength(Size size) {
        return table.get(size)[LENGTH];
    }

    public double shortSleeveLength(Size size) {
        return table.get(size)[SHORT_SLEEVE];
    }

    public double longSleeveLength(Size size) {
        return table.get(size)[LONG_SLEEVE];
    }

    public double sleeveWidth(Size size) {
        return table.get(size)[SLEEVE_WIDTH];
    }

    public double neckOpening(Size size) {
        return table.get(size)[NECK];
    }

    /** How many centimetres one shirt-coordinate unit is for this size. */
    public double cmPerUnit(Size size) {
        return frontWidth(size) / FRONT_WIDTH_UNITS;
    }

    /** Converts a length in shirt coordinates into centimetres, rounded to whole cm. */
    public long toCm(double units, Size size) {
        return Math.round(units * cmPerUnit(size));
    }
}
