package com.clothcraft.service;

import java.awt.image.BufferedImage;

/**
 * Simple background removal for uploaded images (no AI): pixels that are connected
 * to a starting point and have a similar color are made transparent (a "flood fill"
 * with a color tolerance, like the magic eraser of image editors).
 * <ul>
 *     <li>{@link #removeFromEdges} starts from every pixel on the border, which removes a
 *     plain or nearly plain background in one step;</li>
 *     <li>{@link #removeRegion} starts from one pixel, e.g. where the user clicked, to remove
 *     the remaining parts of a busier background;</li>
 *     <li>{@link #trim} cuts away the empty transparent border.</li>
 * </ul>
 * The methods never change the given image; they return a new one.
 */
public class BackgroundRemover {

    /**
     * @param tolerance 0 = only exactly the same color, 1 = every color
     * @param smoothEdges if true, pixels next to the removed area that are almost
     *                    background-colored become half transparent (softer edges)
     */
    public BufferedImage removeFromEdges(BufferedImage source, double tolerance, boolean smoothEdges) {
        BufferedImage image = toArgb(source);
        int w = image.getWidth();
        int h = image.getHeight();
        boolean[] removed = new boolean[w * h];
        int[] queue = new int[w * h];
        int head = 0, tail = 0;
        for (int x = 0; x < w; x++) {
            tail = seed(image, removed, queue, tail, x, 0, x, 0);
            tail = seed(image, removed, queue, tail, x, h - 1, x, h - 1);
        }
        for (int y = 0; y < h; y++) {
            tail = seed(image, removed, queue, tail, 0, y, 0, y);
            tail = seed(image, removed, queue, tail, w - 1, y, w - 1, y);
        }
        // every seed compares against its own border color, which handles gradients
        flood(image, removed, queue, head, tail, tolerance);
        return apply(image, removed, tolerance, smoothEdges);
    }

    /** Removes the region of similar color that contains the pixel (x, y). */
    public BufferedImage removeRegion(BufferedImage source, int x, int y, double tolerance, boolean smoothEdges) {
        BufferedImage image = toArgb(source);
        int w = image.getWidth();
        int h = image.getHeight();
        if (x < 0 || y < 0 || x >= w || y >= h) {
            return image;
        }
        boolean[] removed = new boolean[w * h];
        int[] queue = new int[w * h];
        int tail = seed(image, removed, queue, 0, x, y, x, y);
        flood(image, removed, queue, 0, tail, tolerance);
        return apply(image, removed, tolerance, smoothEdges);
    }

    /** Cuts the image to the smallest rectangle that still contains every visible pixel. */
    public BufferedImage trim(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((source.getRGB(x, y) >>> 24) > 16) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) {
            return toArgb(source); // nothing visible: keep as it is
        }
        BufferedImage out = new BufferedImage(maxX - minX + 1, maxY - minY + 1, BufferedImage.TYPE_INT_ARGB);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                out.setRGB(x - minX, y - minY, source.getRGB(x, y));
            }
        }
        return out;
    }

    /**
     * Turns a picture into a one-colour "ink mask": dark parts become solid ink, light parts
     * become transparent (with soft steps in between). The result can then be printed in any
     * ink colour, exactly like the built-in graphics.
     */
    public BufferedImage toInkMask(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = source.getRGB(x, y);
                int a = argb >>> 24;
                int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
                double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
                double ink = Math.max(0, Math.min(1, (0.88 - lum) / 0.6)); // white = no ink, dark = full ink
                int alpha = (int) Math.round(a * ink);
                out.setRGB(x, y, (alpha << 24) | 0xFFFFFF);
            }
        }
        return out;
    }

    /** How many pixels are (almost) fully transparent, between 0 and 1. */
    public static double transparentShare(BufferedImage image) {
        long count = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) < 16) {
                    count++;
                }
            }
        }
        return (double) count / ((long) image.getWidth() * image.getHeight());
    }

    // ------------------------------------------------------------------ helpers

    /** Reference color of every queued pixel (the color of the seed it grew from). */
    private int[] reference;

    private int seed(BufferedImage image, boolean[] removed, int[] queue, int tail,
                     int x, int y, int refX, int refY) {
        int w = image.getWidth();
        if (reference == null || reference.length != removed.length) {
            reference = new int[removed.length];
        }
        int i = y * w + x;
        if (removed[i]) {
            return tail;
        }
        removed[i] = true;
        reference[i] = image.getRGB(refX, refY);
        queue[tail++] = i;
        return tail;
    }

    private void flood(BufferedImage image, boolean[] removed, int[] queue, int head, int tail, double tolerance) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (head < tail) {
            int i = queue[head++];
            int x = i % w;
            int y = i / w;
            int ref = reference[i];
            for (int k = 0; k < 4; k++) {
                int nx = x + dx[k];
                int ny = y + dy[k];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                int n = ny * w + nx;
                if (!removed[n] && distance(image.getRGB(nx, ny), ref) <= tolerance) {
                    removed[n] = true;
                    reference[n] = ref;
                    queue[tail++] = n;
                }
            }
        }
    }

    private BufferedImage apply(BufferedImage image, boolean[] removed, double tolerance, boolean smoothEdges) {
        int w = image.getWidth();
        int h = image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int argb = image.getRGB(x, y);
                if (removed[i]) {
                    out.setRGB(x, y, argb & 0x00FFFFFF);
                } else if (smoothEdges && touchesRemoved(removed, w, h, x, y)) {
                    // a pixel on the edge: the closer its color is to the background, the more transparent
                    int ref = nearestReference(removed, w, h, x, y);
                    double d = distance(argb, ref);
                    double keep = Math.min(1, Math.max(0.25, (d - tolerance) / (tolerance * 1.5 + 0.06)));
                    int alpha = (int) ((argb >>> 24) * keep);
                    out.setRGB(x, y, (alpha << 24) | (argb & 0x00FFFFFF));
                } else {
                    out.setRGB(x, y, argb);
                }
            }
        }
        return out;
    }

    private static boolean touchesRemoved(boolean[] removed, int w, int h, int x, int y) {
        return (x > 0 && removed[y * w + x - 1]) || (x < w - 1 && removed[y * w + x + 1])
                || (y > 0 && removed[(y - 1) * w + x]) || (y < h - 1 && removed[(y + 1) * w + x]);
    }

    private int nearestReference(boolean[] removed, int w, int h, int x, int y) {
        if (x > 0 && removed[y * w + x - 1]) {
            return reference[y * w + x - 1];
        }
        if (x < w - 1 && removed[y * w + x + 1]) {
            return reference[y * w + x + 1];
        }
        if (y > 0 && removed[(y - 1) * w + x]) {
            return reference[(y - 1) * w + x];
        }
        return reference[(y + 1) * w + x];
    }

    /**
     * Color distance between 0 (same) and 1 (black vs white). Pixels that are already
     * transparent count as background, so a PNG with a transparent border also works.
     */
    static double distance(int a, int b) {
        int aa = a >>> 24;
        int ab = b >>> 24;
        if (aa < 16 && ab < 16) {
            return 0;
        }
        if (aa < 16 || ab < 16) {
            return 1;
        }
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        int db = (a & 0xFF) - (b & 0xFF);
        return Math.sqrt(dr * dr + dg * dg + db * db) / 441.673;
    }

    private static BufferedImage toArgb(BufferedImage source) {
        BufferedImage out = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return out;
    }
}
