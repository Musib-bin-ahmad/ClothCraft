package com.clothcraft.model;

/**
 * The side seams where the front and back pieces are sewn together, and the mapping
 * between the two pieces there.
 * <p>
 * Both pieces use the same flat coordinates. Below the armpit (y &ge; {@link #ARMPIT_Y})
 * the side seam is the straight line from (222, 118) to (230, 262) on the right and its
 * mirror image on the left, so the half width of the body is
 * <pre>  halfWidth(y) = 72 + (y - 118) / 18 </pre>
 * Going round the body, the front's left edge (x = 150 - halfWidth) is sewn to the back's
 * right edge (x = 150 + halfWidth) and vice versa. So a point that is d units past the
 * seam on one piece is d units inside the other piece:
 * <pre>  x_other = x &plusmn; 2 · halfWidth(y) </pre>
 * This is an affine map (a shear), so a print crossing the seam can simply be drawn on
 * the other piece with that transform and both halves meet exactly on the 3D shirt.
 */
public final class SideSeam {

    /** Height of the armpit: above it the sides are armholes, not seams. */
    public static final double ARMPIT_Y = 118;

    private SideSeam() {
    }

    /** Half the width of the body piece at height y (centre line x = 150). */
    public static double halfWidth(double y) {
        return 72 + (Math.max(ARMPIT_Y, y) - ARMPIT_Y) / 18;
    }

    /** True if x lies outside the piece, past the left or right side seam. */
    public static boolean isBeyondSeam(double x, double y) {
        return Math.abs(x - 150) > halfWidth(y);
    }

    /** The same point of the fabric expressed in the coordinates of the other body piece. */
    public static double toOtherPiece(double x, double y) {
        double shift = 2 * halfWidth(y);
        return x < 150 ? x + shift : x - shift;
    }

    /**
     * The coefficients of x' = x + sign · (a · y + b), i.e. sign · 2 · halfWidth(y) for
     * y &ge; ARMPIT_Y: returns {a, b}.
     */
    public static double[] shiftCoefficients() {
        return new double[]{1.0 / 9, 144 - ARMPIT_Y / 9};
    }
}
