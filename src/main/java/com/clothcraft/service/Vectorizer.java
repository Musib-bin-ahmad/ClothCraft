package com.clothcraft.service;

import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Turns a picture (pixels) into vector art (outlines), like the "image trace" of design
 * programs. Vector art is sharp at any size, so it never gets blurry on the shirt.
 * <ol>
 *     <li>The picture is reduced to a few colours (k-means clustering of the opaque pixels).</li>
 *     <li>Every colour becomes a mask; tiny specks are cleaned with a 3 × 3 majority filter.</li>
 *     <li>The borders of each mask are followed along the pixel edges, giving closed outlines
 *     (holes are separate outlines; the even-odd rule fills them correctly).</li>
 *     <li>The staircase outlines are smoothed: the middle of every pixel edge is used, the
 *     outline is simplified (Douglas–Peucker) and drawn with quadratic curves.</li>
 * </ol>
 * Works best for logos, lettering and graphics with flat colours; photos become a
 * poster-like picture with the chosen number of colours.
 */
public final class Vectorizer {

    /** The picture is traced at most this big (more detail does not make logos better, only slower). */
    public static final int MAX_TRACE_SIZE = 640;

    private Vectorizer() {
    }

    /**
     * @param colours    number of colours (1 = one silhouette in one ink)
     * @param smoothness 0 (follow the pixels closely) … 3 (very smooth)
     */
    public static VectorArt trace(BufferedImage source, int colours, double smoothness) {
        int k = Math.max(1, Math.min(8, colours));
        BufferedImage img = shrink(source);
        int w = img.getWidth(), h = img.getHeight();
        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
        boolean[] opaque = new boolean[w * h];
        int count = 0;
        for (int i = 0; i < argb.length; i++) {
            opaque[i] = (argb[i] >>> 24) >= 128;
            if (opaque[i]) {
                count++;
            }
        }
        List<VectorArt.Layer> layers = new ArrayList<>();
        if (count == 0) {
            return new VectorArt(w, h, layers);
        }
        int[] centres = k == 1 ? new int[]{average(argb, opaque)} : kMeans(argb, opaque, k);
        int[] label = new int[w * h];
        for (int i = 0; i < label.length; i++) {
            label[i] = opaque[i] ? nearest(argb[i], centres) : -1;
        }
        label = majority(label, w, h);
        double epsilon = 0.35 + 0.55 * Math.max(0, Math.min(3, smoothness));
        // big areas first, so smaller details are drawn on top of them
        Integer[] order = new Integer[centres.length];
        int[] area = new int[centres.length];
        for (int l : label) {
            if (l >= 0) {
                area[l]++;
            }
        }
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        java.util.Arrays.sort(order, (a, b) -> Integer.compare(area[b], area[a]));
        for (int c : order) {
            if (area[c] < 4) {
                continue;
            }
            boolean[] mask = new boolean[w * h];
            for (int i = 0; i < mask.length; i++) {
                mask[i] = label[i] == c;
            }
            Path2D path = outline(mask, w, h, epsilon, 3 + 8 * Math.max(0, Math.min(3, smoothness)));
            layers.add(new VectorArt.Layer(centres[c] & 0xFFFFFF, path));
        }
        return new VectorArt(w, h, layers);
    }

    // ------------------------------------------------------------------ colours

    private static BufferedImage shrink(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        double s = Math.min(1.0, (double) MAX_TRACE_SIZE / Math.max(w, h));
        int nw = Math.max(1, (int) Math.round(w * s)), nh = Math.max(1, (int) Math.round(h * s));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    private static int average(int[] argb, boolean[] opaque) {
        long r = 0, g = 0, b = 0, n = 0;
        for (int i = 0; i < argb.length; i++) {
            if (opaque[i]) {
                r += (argb[i] >> 16) & 0xFF;
                g += (argb[i] >> 8) & 0xFF;
                b += argb[i] & 0xFF;
                n++;
            }
        }
        return n == 0 ? 0 : (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }

    /** k-means in RGB space on a sample of the opaque pixels (deterministic seed). */
    static int[] kMeans(int[] argb, boolean[] opaque, int k) {
        List<Integer> sample = new ArrayList<>();
        int opaqueCount = 0;
        for (boolean o : opaque) {
            if (o) {
                opaqueCount++;
            }
        }
        int step = Math.max(1, opaqueCount / 20000);
        int seen = 0;
        for (int i = 0; i < argb.length; i++) {
            if (opaque[i] && seen++ % step == 0) {
                sample.add(argb[i] & 0xFFFFFF);
            }
        }
        Random random = new Random(42);
        double[][] c = new double[k][3];
        // k-means++ start: spread the first centres
        int first = sample.get(random.nextInt(sample.size()));
        c[0] = rgb(first);
        for (int j = 1; j < k; j++) {
            double best = -1;
            int pick = first;
            for (int t = 0; t < 400; t++) {
                int cand = sample.get(random.nextInt(sample.size()));
                double d = Double.MAX_VALUE;
                for (int q = 0; q < j; q++) {
                    d = Math.min(d, dist(rgb(cand), c[q]));
                }
                if (d > best) {
                    best = d;
                    pick = cand;
                }
            }
            c[j] = rgb(pick);
        }
        for (int iter = 0; iter < 12; iter++) {
            double[][] sum = new double[k][3];
            int[] n = new int[k];
            for (int px : sample) {
                double[] p = rgb(px);
                int best = 0;
                double bd = Double.MAX_VALUE;
                for (int j = 0; j < k; j++) {
                    double d = dist(p, c[j]);
                    if (d < bd) {
                        bd = d;
                        best = j;
                    }
                }
                sum[best][0] += p[0];
                sum[best][1] += p[1];
                sum[best][2] += p[2];
                n[best]++;
            }
            for (int j = 0; j < k; j++) {
                if (n[j] > 0) {
                    c[j] = new double[]{sum[j][0] / n[j], sum[j][1] / n[j], sum[j][2] / n[j]};
                }
            }
        }
        int[] out = new int[k];
        for (int j = 0; j < k; j++) {
            out[j] = ((int) Math.round(c[j][0]) << 16) | ((int) Math.round(c[j][1]) << 8) | (int) Math.round(c[j][2]);
        }
        return out;
    }

    private static double[] rgb(int px) {
        return new double[]{(px >> 16) & 0xFF, (px >> 8) & 0xFF, px & 0xFF};
    }

    private static double dist(double[] a, double[] b) {
        double dr = a[0] - b[0], dg = a[1] - b[1], db = a[2] - b[2];
        return 0.3 * dr * dr + 0.59 * dg * dg + 0.11 * db * db;
    }

    private static int nearest(int px, int[] centres) {
        double[] p = rgb(px);
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int j = 0; j < centres.length; j++) {
            double d = dist(p, rgb(centres[j]));
            if (d < bd) {
                bd = d;
                best = j;
            }
        }
        return best;
    }

    /** Each pixel takes the label most of its 3 × 3 neighbours have (removes single-pixel specks). */
    private static int[] majority(int[] label, int w, int h) {
        int[] out = label.clone();
        Map<Integer, Integer> votes = new HashMap<>();
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                votes.clear();
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        votes.merge(label[(y + dy) * w + x + dx], 1, Integer::sum);
                    }
                }
                int best = label[y * w + x];
                int bestVotes = votes.get(best);
                for (Map.Entry<Integer, Integer> e : votes.entrySet()) {
                    if (e.getValue() > bestVotes) {
                        best = e.getKey();
                        bestVotes = e.getValue();
                    }
                }
                if (bestVotes >= 5) {
                    out[y * w + x] = best;
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ outlines

    /** All outlines of a mask as one smoothed path (even-odd fill). */
    static Path2D outline(boolean[] mask, int w, int h, double epsilon) {
        return outline(mask, w, h, epsilon, 0);
    }

    /** @param minArea outlines enclosing less than this many pixels are dropped (specks, tiny holes) */
    static Path2D outline(boolean[] mask, int w, int h, double epsilon, double minArea) {
        // directed pixel edges with the inside on the left; vertices are pixel corners
        Map<Long, List<long[]>> from = new HashMap<>();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!mask[y * w + x]) {
                    continue;
                }
                if (y == 0 || !mask[(y - 1) * w + x]) {
                    edge(from, x + 1, y, x, y);          // top edge, going left
                }
                if (y == h - 1 || !mask[(y + 1) * w + x]) {
                    edge(from, x, y + 1, x + 1, y + 1);  // bottom edge, going right
                }
                if (x == 0 || !mask[y * w + x - 1]) {
                    edge(from, x, y, x, y + 1);          // left edge, going down
                }
                if (x == w - 1 || !mask[y * w + x + 1]) {
                    edge(from, x + 1, y + 1, x + 1, y);  // right edge, going up
                }
            }
        }
        Path2D path = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        while (!from.isEmpty()) {
            Long startKey = from.keySet().iterator().next();
            List<double[]> loop = new ArrayList<>();
            long key = startKey;
            int guard = 0;
            while (guard++ < 4_000_000) {
                List<long[]> outs = from.get(key);
                if (outs == null || outs.isEmpty()) {
                    break;
                }
                long[] e = outs.remove(outs.size() - 1);
                if (outs.isEmpty()) {
                    from.remove(key);
                }
                // the middle of the pixel edge: removes the staircase
                loop.add(new double[]{(e[0] + e[2]) / 2.0, (e[1] + e[3]) / 2.0});
                key = key(e[2], e[3]);
                if (key == startKey) {
                    break;
                }
            }
            if (loop.size() >= 3 && Math.abs(area(loop)) >= minArea) {
                addSmooth(path, simplify(loop, epsilon));
            }
        }
        return path;
    }

    /** Signed area of a closed polygon (shoelace formula). */
    static double area(List<double[]> p) {
        double a = 0;
        for (int i = 0; i < p.size(); i++) {
            double[] u = p.get(i), v = p.get((i + 1) % p.size());
            a += u[0] * v[1] - v[0] * u[1];
        }
        return a / 2;
    }

    private static void edge(Map<Long, List<long[]>> from, long x1, long y1, long x2, long y2) {
        from.computeIfAbsent(key(x1, y1), q -> new ArrayList<>(2)).add(new long[]{x1, y1, x2, y2});
    }

    private static long key(long x, long y) {
        return (x << 32) | (y & 0xFFFFFFFFL);
    }

    /** Douglas–Peucker for a closed outline. */
    static List<double[]> simplify(List<double[]> pts, double eps) {
        if (pts.size() < 8) {
            return pts;
        }
        // split the loop at the point farthest from the first one
        int far = 0;
        double best = -1;
        for (int i = 1; i < pts.size(); i++) {
            double d = Math.hypot(pts.get(i)[0] - pts.get(0)[0], pts.get(i)[1] - pts.get(0)[1]);
            if (d > best) {
                best = d;
                far = i;
            }
        }
        List<double[]> a = dp(pts.subList(0, far + 1), eps);
        List<double[]> b = new ArrayList<>(pts.subList(far, pts.size()));
        b.add(pts.get(0));
        List<double[]> bs = dp(b, eps);
        List<double[]> out = new ArrayList<>(a);
        out.addAll(bs.subList(1, bs.size() - 1));
        return out.size() >= 3 ? out : pts;
    }

    private static List<double[]> dp(List<double[]> pts, double eps) {
        int n = pts.size();
        if (n < 3) {
            return new ArrayList<>(pts);
        }
        double[] a = pts.get(0), b = pts.get(n - 1);
        double dx = b[0] - a[0], dy = b[1] - a[1];
        double len = Math.hypot(dx, dy);
        int idx = -1;
        double max = -1;
        for (int i = 1; i < n - 1; i++) {
            double[] p = pts.get(i);
            double d = len < 1e-9 ? Math.hypot(p[0] - a[0], p[1] - a[1])
                    : Math.abs(dy * p[0] - dx * p[1] + b[0] * a[1] - b[1] * a[0]) / len;
            if (d > max) {
                max = d;
                idx = i;
            }
        }
        if (max <= eps) {
            List<double[]> two = new ArrayList<>();
            two.add(a);
            two.add(b);
            return two;
        }
        List<double[]> left = dp(pts.subList(0, idx + 1), eps);
        List<double[]> right = dp(pts.subList(idx, n), eps);
        List<double[]> out = new ArrayList<>(left.subList(0, left.size() - 1));
        out.addAll(right);
        return out;
    }

    /**
     * A smooth closed curve through the outline: quadratic curves from edge middle to edge
     * middle with the corners as control points; corners (&lt; about 105°) stay sharp.
     */
    private static void addSmooth(Path2D path, List<double[]> p) {
        int n = p.size();
        double[] m0 = mid(p.get(n - 1), p.get(0));
        path.moveTo(m0[0], m0[1]);
        for (int i = 0; i < n; i++) {
            double[] prev = p.get((i - 1 + n) % n), cur = p.get(i), next = p.get((i + 1) % n);
            double[] m = mid(cur, next);
            if (sharp(prev, cur, next)) {
                path.lineTo(cur[0], cur[1]);
                path.lineTo(m[0], m[1]);
            } else {
                path.quadTo(cur[0], cur[1], m[0], m[1]);
            }
        }
        path.closePath();
    }

    private static double[] mid(double[] a, double[] b) {
        return new double[]{(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
    }

    private static boolean sharp(double[] a, double[] b, double[] c) {
        double ux = a[0] - b[0], uy = a[1] - b[1], vx = c[0] - b[0], vy = c[1] - b[1];
        double lu = Math.hypot(ux, uy), lv = Math.hypot(vx, vy);
        if (lu < 2.5 || lv < 2.5) {
            return false; // short pieces belong to curves
        }
        double cos = (ux * vx + uy * vy) / (lu * lv);
        return cos > -0.25; // a corner of less than about 105° stays a real corner
    }
}
