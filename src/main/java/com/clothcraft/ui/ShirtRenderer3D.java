package com.clothcraft.ui;

import com.clothcraft.fabric.Denim;
import com.clothcraft.fabric.Linen;
import com.clothcraft.fabric.Silk;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.ColorZone;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A small software 3D renderer for the shirt, written for ClothCraft (no 3D library).
 *
 * <h2>Model ("ghost mannequin")</h2>
 * The shirt is shaped as if it were worn by an invisible body, like product photos in
 * online shops:
 * <ul>
 *     <li>the <b>body</b> is built from the flat front and back pattern pieces: every point
 *     of a piece is pushed forwards (front) or backwards (back) by a depth that follows a
 *     rounded chest, closes at the shoulders and has soft drape folds;</li>
 *     <li>each <b>sleeve</b> is a tube that starts in the armhole (shoulder tip to armpit)
 *     and bends down along a curve;</li>
 *     <li>the <b>neck rib</b> (or polo collar stand) is a tube that runs around the neckline;</li>
 *     <li>through the neck opening you see the <b>inside</b> of the back with a label.</li>
 * </ul>
 * The prints come from the same flat drawings as the editor ({@link ShirtPainter}),
 * used as textures, so a print is in exactly the same place in both views.
 *
 * <h2>Rendering</h2>
 * Vertices are rotated (yaw, pitch) and projected with perspective. Triangles are filled
 * pixel by pixel with a depth buffer. For every pixel the normal is interpolated and a
 * studio lighting model is evaluated: soft "wrapped" key light, fill light, sky/ground
 * ambient, ambient occlusion near the seams, a rim sheen for cloth and a highlight for silk.
 * <p>
 * Every rendered frame also remembers, for every pixel, which piece and which point of
 * the piece is visible there ({@link Frame#pick}). The 3D view uses this to let the user
 * click and drag prints directly on the shirt.
 */
public class ShirtRenderer3D {

    private static final int TEX_SCALE = 4; // texture pixels per shirt unit (about 12 px per cm: sharp when zoomed in)
    private static final double CAMERA_DISTANCE = 1300;
    private static final double[] KEY = normalize(-0.55, 0.55, 0.63);
    private static final double[] FILL = normalize(0.75, 0.05, 0.55);
    /** Depth advantage of outside faces over inside faces, so seams never show the inside. */
    private static final float OUTSIDE_BONUS = 2.5f;

    /** One texture as raw ARGB pixels. */
    private record Texture(int[] px, int w, int h) {
        int sample(double u, double v) {
            int x = (int) u;
            int y = (int) v;
            x = x < 0 ? 0 : x >= w ? w - 1 : x;
            y = y < 0 ? 0 : y >= h ? h - 1 : y;
            return px[y * w + x];
        }

        /** Smooth sampling: blends the four nearest texels (sharper prints, no blocky pixels). */
        int sampleSmooth(double u, double v) {
            u -= 0.5;
            v -= 0.5;
            int x0 = (int) Math.floor(u);
            int y0 = (int) Math.floor(v);
            double fx = u - x0;
            double fy = v - y0;
            int x1 = Math.min(w - 1, Math.max(0, x0 + 1));
            int y1 = Math.min(h - 1, Math.max(0, y0 + 1));
            x0 = Math.min(w - 1, Math.max(0, x0));
            y0 = Math.min(h - 1, Math.max(0, y0));
            int a = px[y0 * w + x0], b = px[y0 * w + x1], c = px[y1 * w + x0], d = px[y1 * w + x1];
            int out = 0;
            for (int shift = 0; shift <= 24; shift += 8) {
                double top = ((a >>> shift) & 0xFF) * (1 - fx) + ((b >>> shift) & 0xFF) * fx;
                double bottom = ((c >>> shift) & 0xFF) * (1 - fx) + ((d >>> shift) & 0xFF) * fx;
                out |= ((int) (top * (1 - fy) + bottom * fy + 0.5) & 0xFF) << shift;
            }
            return out;
        }
    }

    /** A part of the mesh with its own texture. */
    private static final class Part {
        final int id;
        final PrintArea area;          // null for parts without prints (rib)
        final List<double[]> vertices = new ArrayList<>(); // x y z nx ny nz u v ao
        final List<int[]> triangles = new ArrayList<>();
        Texture texture;
        Texture inside;                // texture of the inner side, null = plain inside colour
        int insideColor;               // plain inside colour of this part (0 = the body's)
        double uScale = 1;             // texture pixels per stored u
        double vScale = 1;

        Part(int id, PrintArea area) {
            this.id = id;
            this.area = area;
        }

        int add(double[] p, double[] n, double u, double v, double ao) {
            vertices.add(new double[]{p[0], p[1], p[2], n[0], n[1], n[2], u, v, ao});
            return vertices.size() - 1;
        }
    }

    /** What the user sees at one pixel: a print area and the point on that piece. */
    public record Pick(PrintArea area, double x, double y) {
    }

    /** A rendered picture plus the information needed to pick pieces with the mouse. */
    public static final class Frame {
        public final BufferedImage image;
        private final int[] part;
        private final float[] u, v;
        private final List<Part> parts;

        Frame(BufferedImage image, int[] part, float[] u, float[] v, List<Part> parts) {
            this.image = image;
            this.part = part;
            this.u = u;
            this.v = v;
            this.parts = parts;
        }

        /** The print area and piece coordinates at pixel (x, y), or null for background / rib / inside. */
        public Pick pick(int x, int y) {
            int w = image.getWidth();
            if (x < 0 || y < 0 || x >= w || y >= image.getHeight()) {
                return null;
            }
            int id = part[y * w + x];
            if (id <= 0) {
                return null;
            }
            for (Part p : parts) {
                if (p.id == id && p.area != null) {
                    return new Pick(p.area, u[y * w + x] / TEX_SCALE, v[y * w + x] / TEX_SCALE);
                }
            }
            return null;
        }
    }

    // ------------------------------------------------------------------ state

    private Texture front, back, leftSleeve, rightSleeve, rib, hemRib, cuffRib, insideBack;
    private int[] baseFront, baseBack, baseLeft, baseRight;
    private String baseKey;
    private List<Part> parts = new ArrayList<>();
    private String meshKey;
    private double fitRadius = 150, fitTop = 150, fitBottom = -100;
    private int insideRgb;
    // studio settings (Studio tab): key light direction and strength, fabric sheen, backdrop, camera focus
    private double[] key = KEY;
    private double lightGain = 1;
    private double sheenGain = 1;
    private Color backdrop;
    private double neckFocus;
    private String insideKey = "";
    private double specular, specularPower, sheen;


    // ================================================================== textures

    /**
     * Repaints the textures from the design (the fabric part is cached, so moving a print
     * only repaints the prints) and rebuilds the mesh if collar or sleeves changed.
     *
     * @param selected print to outline on the shirt, or null
     */
    public void update(Shirt shirt, Sticker selected) {
        measurePattern();
        int tw = (int) Shirt.WIDTH * TEX_SCALE;
        int th = (int) Shirt.HEIGHT * TEX_SCALE;
        int sw = (int) PrintArea.SLEEVE_WIDTH * TEX_SCALE;
        int sh = (int) ShirtPainter.sleeveLength(shirt.getSleeves()) * TEX_SCALE;
        boolean hasSleeves = shirt.getSleeves() != SleeveType.SLEEVELESS;

        // 1. fabric without prints: only repainted when colour, fabric, collar, pocket or sleeves change
        String key = shirt.getColorRgb() + "|" + shirt.getZoneColorOverride(ColorZone.SLEEVES)
                + "|" + shirt.getZoneColorOverride(ColorZone.COLLAR) + "|" + shirt.getZoneColorOverride(ColorZone.CUFFS)
                + "|" + shirt.getZoneColorOverride(ColorZone.HEM)
                + "|" + shirt.getFabric().getName() + "|" + shirt.getCollar()
                + "|" + shirt.getPocket() + "|" + shirt.getSleeves();
        if (!key.equals(baseKey)) {
            Shirt plain = shirt.copy();
            for (Sticker s : new ArrayList<>(plain.getStickers())) {
                plain.removeSticker(s);
            }
            baseFront = pixels(tw, th, g -> {
                paintSeamMargin(g, plain, ShirtPainter.frontShape(plain.getCollar()));
                ShirtPainter.paintFront(g, plain, false);
            });
            baseBack = pixels(tw, th, g -> {
                paintSeamMargin(g, plain, ShirtPainter.backShape());
                ShirtPainter.paintBack(g, plain, false);
            });
            if (hasSleeves) {
                baseLeft = pixels(sw, sh, g -> ShirtPainter.paintSleeve(g, plain, PrintArea.LEFT_SLEEVE, null));
                baseRight = pixels(sw, sh, g -> ShirtPainter.paintSleeve(g, plain, PrintArea.RIGHT_SLEEVE, null));
            }
            Color base = new Color(shirt.getColorRgb());
            insideRgb = ShirtPainter.shade(base, 0.92).getRGB();
            // finished edges: each colour zone has its own rib texture (shared when the colours are equal)
            java.util.Map<Integer, Texture> ribs = new java.util.HashMap<>();
            java.util.function.IntFunction<Texture> ribFor = rgb ->
                    ribs.computeIfAbsent(rgb, c -> new Texture(ribPixels(new Color(c)), 1024, 16));
            hemRib = ribFor.apply(shirt.getZoneColorRgb(ColorZone.HEM));
            rib = ribFor.apply(shirt.getZoneColorRgb(ColorZone.COLLAR));
            cuffRib = ribFor.apply(shirt.getZoneColorRgb(ColorZone.CUFFS));

            baseKey = key;
        }

        // the inside of the back with the neck label: repainted only when the label changes
        String labelKey = key + "|" + labelSignature(shirt);
        if (!labelKey.equals(insideKey)) {
            insideBack = new Texture(pixels(tw, th, g -> paintInsideBack(g, shirt)), tw, th);
            insideKey = labelKey;
        }

        // 2. prints on top of a copy of the fabric
        // prints may run a little past the side seams into the seam margin: the mesh samples
        // the texture right up to (and a hair past) the seam, so the join shows no fabric strip
        front = withPrints(baseFront, tw, th, shirt, PrintArea.FRONT, withSeamMargin(ShirtPainter.frontShape(shirt.getCollar())), selected);
        back = withPrints(baseBack, tw, th, shirt, PrintArea.BACK, withSeamMargin(ShirtPainter.backShape()), selected);
        if (hasSleeves) {
            Shape rect = new Rectangle2D.Double(0, 0, PrintArea.SLEEVE_WIDTH, ShirtPainter.sleeveLength(shirt.getSleeves()));
            leftSleeve = withPrints(baseLeft, sw, sh, shirt, PrintArea.LEFT_SLEEVE, rect, selected);
            rightSleeve = withPrints(baseRight, sw, sh, shirt, PrintArea.RIGHT_SLEEVE, rect, selected);
        }

        if (shirt.getFabric() instanceof Silk) {
            specular = 0.42;
            specularPower = 26;
            sheen = 0.10;
        } else if (shirt.getFabric() instanceof Denim) {
            specular = 0.03;
            specularPower = 8;
            sheen = 0.05;
        } else if (shirt.getFabric() instanceof Linen) {
            specular = 0.05;
            specularPower = 10;
            sheen = 0.12;
        } else {
            specular = 0.05;
            specularPower = 10;
            sheen = 0.18; // cotton: soft fuzzy rim
        }

        String mk = shirt.getCollar() + "|" + shirt.getSleeves();
        if (!mk.equals(meshKey)) {
            buildMesh(shirt);
            meshKey = mk;
        }
        for (Part p : parts) {
            p.texture = switch (p.id) {
                case 1 -> front;
                case 2 -> back;
                case 3 -> leftSleeve;
                case 4 -> rightSleeve;
                case 6 -> hemRib;
                case 7 -> cuffRib;
                case 8 -> rib; // armholes of a sleeveless shirt match the collar
                default -> rib;
            };
            if (p.id == 2) {
                p.inside = insideBack;
            }
            // the inside of each sleeve has the sleeve colour (colour blocking), the rest the body colour
            p.insideColor = p.id == 3 || p.id == 4
                    ? ShirtPainter.shade(new Color(shirt.getSleeveColorRgb()), 0.92).getRGB() : 0;
        }
    }

    private interface Painter {
        void paint(Graphics2D g);
    }

    /** Everything that changes how the label looks (its prints and their placement / style). */
    private static String labelSignature(Shirt shirt) {
        StringBuilder sb = new StringBuilder();
        for (Sticker s : shirt.getStickers(PrintArea.LABEL)) {
            sb.append(s).append(s.getTintRgb()).append(s.getRotation()).append(s.isFlippedH()).append(s.isFlippedV())
                    .append(s.getOpacity()).append(System.identityHashCode(s)).append(';');
            if (s instanceof com.clothcraft.model.TextSticker t) {
                sb.append(t.getFontName()).append(t.getOutlineRgb()).append(t.isArched());
            }
        }
        sb.append(shirt.getZoneColorRgb(com.clothcraft.model.ColorZone.COLLAR));
        return sb.toString();
    }

    private static int[] pixels(int w, int h, Painter painter) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.scale(TEX_SCALE, TEX_SCALE);
        painter.paint(g);
        g.dispose();
        return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
    }

    private static Texture withPrints(int[] base, int w, int h, Shirt shirt, PrintArea area, Shape clip, Sticker selected) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] data = ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
        System.arraycopy(base, 0, data, 0, data.length);
        boolean wrapped = area.isBody() && !shirt.getStickers(area.opposite()).isEmpty();
        if (!shirt.getStickers(area).isEmpty() || wrapped) {
            Graphics2D g = img.createGraphics();
            g.scale(TEX_SCALE, TEX_SCALE);
            ShirtPainter.hints(g);
            ShirtPainter.paintPrints(g, shirt, area, clip);
            if (selected != null && shirt.getStickers().contains(selected)) {
                Rectangle2D r = ShirtPainter.stickerBounds(selected);
                g.setColor(new Color(0xA78BFA));
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
                if (selected.getArea() == area) {
                    g.draw(r);
                } else if (area.isBody() && selected.getArea() == area.opposite() && ShirtPainter.seamSide(selected) != 0) {
                    // the outline continues round the side seam
                    int side = ShirtPainter.seamSide(selected);
                    Graphics2D wg = (Graphics2D) g.create();
                    wg.clip(clip);
                    wg.clip(new Rectangle2D.Double(side < 0 ? 150 : 0, com.clothcraft.model.SideSeam.ARMPIT_Y, 150, Shirt.HEIGHT));
                    wg.transform(ShirtPainter.wrapTransform(side));
                    wg.draw(r);
                    wg.dispose();
                }
            }
            g.dispose();
        }
        return new Texture(data, w, h);
    }

    /** The body piece plus a narrow margin past the side seams (below the armpit). */
    private static Shape withSeamMargin(Shape body) {
        Area region = new Area(body);
        Area margin = new Area(new BasicStroke(10f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(body));
        margin.intersect(new Area(new Rectangle2D.Double(0, com.clothcraft.model.SideSeam.ARMPIT_Y, Shirt.WIDTH,
                ShirtPainter.HEM_Y - 1 - com.clothcraft.model.SideSeam.ARMPIT_Y)));
        region.add(margin);
        return region;
    }

    /** Extends the fabric a little past the side seams and shoulders so front and back meet without gaps. */
    private static void paintSeamMargin(Graphics2D g, Shirt shirt, Shape body) {
        Area region = new Area(new Rectangle2D.Double(0, 0, Shirt.WIDTH, ShirtPainter.HEM_Y - 1));
        region.subtract(new Area(new Rectangle2D.Double(116, 0, 68, 95)));                  // keep the neck opening exact
        Shape oldClip = g.getClip();
        g.clip(region);
        g.setColor(new Color(shirt.getColorRgb()));
        g.fill(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(body));
        g.setClip(oldClip);
    }

    /** Ribbed knit for the neck band: fine stripes across the band. */
    private static int[] ribPixels(Color base) {
        int w = 1024;
        int h = 16;
        int[] px = new int[w * h];
        Color c = ShirtPainter.shade(base, 0.88);
        for (int x = 0; x < w; x++) {
            double f = (x % 4 < 2) ? 1.04 : 0.9;
            int r = Math.min(255, (int) (c.getRed() * f));
            int g = Math.min(255, (int) (c.getGreen() * f));
            int b = Math.min(255, (int) (c.getBlue() * f));
            for (int y = 0; y < h; y++) {
                px[y * w + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return px;
    }

    /** The inside of the back: plain inner fabric and the neck label (prints or the default woven label). */
    private static void paintInsideBack(Graphics2D g, Shirt shirt) {
        ShirtPainter.hints(g);
        g.setColor(ShirtPainter.insideColor(shirt));
        g.fill(new Rectangle2D.Double(0, 0, Shirt.WIDTH, Shirt.HEIGHT));
        // the label is seen from the inside, so it is drawn mirrored
        AffineTransform old = g.getTransform();
        g.translate(Shirt.WIDTH, 0);
        g.scale(-1, 1);
        ShirtPainter.paintLabelContent(g, shirt);
        g.setTransform(old);
    }

    // ================================================================== measuring the pattern

    /** Right edge of the pattern (front = back at the sides) for every quarter unit of height. */
    private static double[] rightEdge;

    /** Measures the outline of the pattern once: x of the right edge for every height. */
    private static synchronized void measurePattern() {
        if (rightEdge != null) {
            return;
        }
        Shape shape = ShirtPainter.backShape();
        int n = (int) (Shirt.HEIGHT * 4) + 2;
        double[] edge = new double[n];
        for (int i = 0; i < n; i++) {
            double y = i / 4.0;
            double found = 150;
            for (double x = 240; x >= 150; x -= 0.05) {
                if (shape.contains(x, y)) {
                    found = x;
                    break;
                }
            }
            edge[i] = found;
        }
        // below the side seam corner the hem curve starts: keep the width of the corner
        int corner = (int) Math.round(ShirtPainter.HEM_Y * 4) - 2;
        for (int i = corner; i < n; i++) {
            edge[i] = edge[corner];
        }
        // remove the tiny steps of the measurement (they would show as faint bands of light)
        double[] smooth = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            int count = 0;
            for (int j = Math.max(0, i - 6); j <= Math.min(n - 1, i + 6); j++) {
                sum += edge[j];
                count++;
            }
            smooth[i] = sum / count;
        }
        rightEdge = smooth;
    }

    /** Half width of the body at height y (distance from the middle to the side seam / armhole). */
    private static double halfWidth(double y) {
        double c = Math.max(0, Math.min(rightEdge.length - 1.001, y * 4));
        int i = (int) c;
        double t = c - i;
        return Math.max(0.5, rightEdge[i] * (1 - t) + rightEdge[i + 1] * t - 150);
    }

    /** First row of the pattern: the neck base. */
    private static final double TOP_Y = 30;
    /** The armhole runs from the shoulder tip down to the armpit. */
    private static final double ARM_TOP = 42, ARM_BOTTOM = 118;

    /** Height of the shoulder line above the point x (the line from the neck base to the shoulder tip). */
    private static double shoulderTop(double x) {
        double d = Math.abs(x - 150);
        if (d <= 28) {
            return TOP_Y;
        }
        return TOP_Y + Math.min(1, (d - 28) / (62 - 28)) * (ARM_TOP - TOP_Y);
    }

    /** Half thickness of the armhole opening at height y (0 at the shoulder tip and the armpit). */
    private static double armholeDepth(double y) {
        if (y <= ARM_TOP || y >= ARM_BOTTOM) {
            return 0;
        }
        return 21 * Math.pow(Math.sin(Math.PI * (y - ARM_TOP) / (ARM_BOTTOM - ARM_TOP)), 0.8);
    }

    // ================================================================== mesh

    private void buildMesh(Shirt shirt) {
        List<Part> list = new ArrayList<>();
        boolean sleeves = shirt.getSleeves() != SleeveType.SLEEVELESS;
        list.addAll(bodyParts(sleeves));
        if (sleeves) {
            list.addAll(sleeveParts(3, PrintArea.LEFT_SLEEVE, shirt.getSleeves(), +1));
            list.addAll(sleeveParts(4, PrintArea.RIGHT_SLEEVE, shirt.getSleeves(), -1));
        } else {
            list.add(tube(8, armholeLoop(+1, 64), 1.6, 1.6, true));
            list.add(tube(8, armholeLoop(-1, 64), 1.6, 1.6, true));
        }
        list.add(neckPart(5, shirt.getCollar()));
        list.add(tube(6, hemLoop(), 1.5, 1.9, true));
        parts = list;
        double radius = 0, top = -1e9, bottom = 1e9;
        for (Part p : list) {
            for (double[] v : p.vertices) {
                radius = Math.max(radius, Math.hypot(v[0], v[2]));
                top = Math.max(top, v[1]);
                bottom = Math.min(bottom, v[1]);
            }
        }
        fitRadius = radius;
        fitTop = top;
        fitBottom = bottom;
    }

    /**
     * How far the body stands out in front of (or behind) the side seams at pattern point (x, y).
     * At the side seams it is 0, so front and back meet exactly; along the armhole it is the
     * half thickness of the armhole opening, so the sleeve has a real opening to grow from.
     */
    private static double depth(double x, double y, boolean isFront) {
        double h = halfWidth(y);
        double dx = (x - 150) / h;
        double across = Math.max(0, 1 - dx * dx);
        // fuller at the chest, a little slimmer at the waist; the back is a bit flatter
        double profile = (0.43 + 0.08 * bump(y, 135, 60) - 0.03 * bump(y, 210, 40) + 0.02 * bump(y, 255, 22))
                * (isFront ? 1.0 : 0.9);
        double fromTop = (y - shoulderTop(x)) / 46.0;
        double fade = fromTop <= 0 ? 0 : Math.pow(smooth01(fromTop), 0.55); // rounded shoulders
        double body = profile * h * fade;
        double edge = armholeDepth(y);
        double z = Math.sqrt(body * body * across + edge * edge * (1 - across));
        // soft drape folds towards the hem and pull lines from the armpits (zero at the seams)
        double inner = Math.sqrt(across);
        double hem = smoothstep(160, 275, y);
        z += hem * 3.0 * inner * Math.sin((x - 150) * 0.082 + (isFront ? 1.7 : 4.1) * noise(x * 0.018, 3.1));
        double side = Math.abs(dx);
        z += bump(y, 150, 34) * smoothstep(0.45, 0.85, side) * 1.5 * inner
                * Math.sin((y - 120) * 0.21 + Math.abs(x - 150) * 0.16);
        z += 0.6 * noise(x * 0.04 + (isFront ? 0 : 50), y * 0.03) * inner * fade;
        return z;
    }

    /**
     * A point of the body for pattern coordinates (x, y) of the front or back piece.
     * <p>
     * The pattern is laid round the body by <b>arc length</b>, like real fabric: every
     * centimetre of the piece covers the same width of the 3D surface, also where the body
     * curves round to the side seam. (A plain projection, x → x - 150, would stretch prints
     * without limit near the seams.) The cross-section is scaled so that its length equals
     * the width of the pattern pieces, and front and back use the same scale so they meet at the seam.
     */
    private static double[] bodyPoint(double x, double y, boolean isFront) {
        double[] xz = crossSection(y, isFront).at(x);
        return isFront ? new double[]{xz[0], 180 - y, xz[1]} : new double[]{-xz[0], 180 - y, -xz[1]};
    }

    /** Samples of one horizontal cut through the front or back of the body. */
    private static final class Section {
        final double h;
        final double[] px = new double[SECTION_SAMPLES + 1];   // 3D x (scaled)
        final double[] pz = new double[SECTION_SAMPLES + 1];   // 3D depth (scaled)
        final double[] arc = new double[SECTION_SAMPLES + 1];  // arc length from the left seam

        Section(double y, boolean isFront) {
            h = halfWidth(y);
            double total = 0;
            for (int i = 0; i <= SECTION_SAMPLES; i++) {
                // cosine spacing: more samples near the seams where the curve bends most
                double t = 0.5 - 0.5 * Math.cos(Math.PI * i / SECTION_SAMPLES);
                double x = 150 - h + 2 * h * t;
                px[i] = x - 150;
                pz[i] = depth(x, y, isFront);
                if (i > 0) {
                    total += Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
                }
                arc[i] = total;
            }
        }

        void scale(double k) {
            for (int i = 0; i <= SECTION_SAMPLES; i++) {
                px[i] *= k;
                pz[i] *= k;
                arc[i] *= k;
            }
        }

        /** The 3D (x, z) of pattern x: the same fraction of the cut's length as of the piece's width. */
        double[] at(double x) {
            int n = SECTION_SAMPLES;
            double s = (x - (150 - h)) / (2 * h) * arc[n];
            if (s <= 0) {
                return new double[]{px[0] + s * (px[1] - px[0]) / Math.max(1e-9, arc[1]), pz[0]};
            }
            if (s >= arc[n]) {
                return new double[]{px[n] + (s - arc[n]) * (px[n] - px[n - 1]) / Math.max(1e-9, arc[n] - arc[n - 1]), pz[n]};
            }
            int lo = 0, hi = n;
            while (hi - lo > 1) {
                int mid = (lo + hi) >>> 1;
                if (arc[mid] <= s) {
                    lo = mid;
                } else {
                    hi = mid;
                }
            }
            double t = (s - arc[lo]) / Math.max(1e-9, arc[hi] - arc[lo]);
            return new double[]{px[lo] + t * (px[hi] - px[lo]), pz[lo] + t * (pz[hi] - pz[lo])};
        }
    }

    private static final int SECTION_SAMPLES = 160;
    private static final java.util.Map<Long, Section> SECTIONS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * The cut at height y (cached; heights are rounded to 1/64 unit). Front and back are
     * scaled with the same factor, so that together they are as long as the two pattern
     * pieces (4h) and their side seam points meet exactly.
     */
    private static Section crossSection(double y, boolean isFront) {
        long key = Math.round(y * 64) * 2 + (isFront ? 1 : 0);
        Section sec = SECTIONS.get(key);
        if (sec == null) {
            double yy = Math.round(y * 64) / 64.0;
            Section f = new Section(yy, true);
            Section b = new Section(yy, false);
            double len = f.arc[SECTION_SAMPLES] + b.arc[SECTION_SAMPLES];
            double k = len <= 0 ? 1 : 4 * f.h / len;
            f.scale(k);
            b.scale(k);
            if (SECTIONS.size() > 20000) {
                SECTIONS.clear();
            }
            long base = Math.round(y * 64) * 2;
            SECTIONS.put(base + 1, f);
            SECTIONS.put(base, b);
            sec = isFront ? f : b;
        }
        return sec;
    }

    /** Surface normal for pattern point (x, y), from the neighbouring points. */
    private static double[] bodyNormal(double x, double y, boolean isFront) {
        double e = 1.0;
        double[] tx = sub(bodyPoint(x + e, y, isFront), bodyPoint(x - e, y, isFront));
        double[] ty = sub(bodyPoint(x, y + e, isFront), bodyPoint(x, y - e, isFront));
        return normalize(cross(ty, tx)); // points outwards for both pieces
    }

    /**
     * The body as one closed surface. Every row goes once around the body: across the
     * front from the left side seam to the right one and back across the back piece.
     * The side seam vertices are shared, so there is no gap and the shading is smooth
     * across the seam. Two parts are made because front and back use different textures.
     */
    private List<Part> bodyParts(boolean sleeves) {
        int n = 56;                                   // columns across one piece
        double step = 2.5;
        int rows = (int) ((ShirtPainter.HEM_Y + 14 - TOP_Y) / step) + 1;
        int ring = 2 * n;                             // vertices around the body (seams shared)
        double[][][] pos = new double[rows][ring][];
        double[][] px = new double[rows][ring];       // pattern x of every vertex
        boolean[][] front = new boolean[rows][ring];
        for (int r = 0; r < rows; r++) {
            double y = TOP_Y + r * step;
            double h = halfWidth(y);
            for (int k = 0; k < ring; k++) {
                boolean f = k <= n;
                // front: k = 0 .. n goes from the left seam (x = 150 - h) to the right seam;
                // back:  k = n .. 2n goes from the right seam back to the left one (back texture x = 150 - X)
                double s = f ? (double) k / n : (double) (2 * n - k) / n;
                double x = 150 - h + 2 * h * s;
                // cosine spacing puts more columns near the seams where the surface bends most
                double sc = 0.5 - 0.5 * Math.cos(Math.PI * s);
                x = 150 - h + 2 * h * sc;
                if (k == n) {
                    f = true;
                }
                px[r][k] = f ? x : 300 - x;
                front[r][k] = f;
                pos[r][k] = f ? bodyPoint(x, y, true) : bodyPoint(300 - x, y, false);
            }
        }
        // normals from the neighbours around the ring and along the rows
        double[][][] nrm = new double[rows][ring][];
        for (int r = 0; r < rows; r++) {
            double y = TOP_Y + r * step;
            boolean opening = armholeDepth(y) > 0.5;
            for (int k = 0; k < ring; k++) {
                int prev = (k - 1 + ring) % ring;
                int next = (k + 1) % ring;
                if (opening && (k == 0 || k == n)) {
                    // at the armhole the front and back edges are not neighbours
                    if (k == 0) {
                        prev = k;
                    } else {
                        next = k;
                    }
                }
                double[] along = sub(pos[r][next], pos[r][prev]);
                double[] down = sub(pos[Math.min(rows - 1, r + 1)][k], pos[Math.max(0, r - 1)][k]);
                double[] nn = normalize(cross(down, along));
                double[] p = pos[r][k];
                if (nn[0] * p[0] + nn[2] * p[2] < 0) {
                    nn = scale(nn, -1);
                }
                nrm[r][k] = nn;
            }
        }
        Part frontPart = new Part(1, PrintArea.FRONT);
        Part backPart = new Part(2, PrintArea.BACK);
        Texture ft = new Texture(baseFront, (int) Shirt.WIDTH * TEX_SCALE, (int) Shirt.HEIGHT * TEX_SCALE);
        Texture bt = new Texture(baseBack, (int) Shirt.WIDTH * TEX_SCALE, (int) Shirt.HEIGHT * TEX_SCALE);
        int[][] fi = new int[rows][ring];
        int[][] bi = new int[rows][ring];
        for (int r = 0; r < rows; r++) {
            double y = TOP_Y + r * step;
            for (int k = 0; k < ring; k++) {
                double x = px[r][k];
                double ao = 1.0;
                if (sleeves) {
                    double d1 = Math.hypot(Math.abs(x - 150) - 72, (y - 112) * 0.8);
                    ao -= 0.26 * Math.exp(-d1 * d1 / (2 * 14 * 14));
                }
                boolean isFront = front[r][k];
                ao -= 0.12 * Math.exp(-Math.pow((y - (isFront ? 70 : 40)) / 10, 2)) * (Math.abs(x - 150) < 40 ? 1 : 0);
                // seam vertices belong to both pieces
                if (k <= n) {
                    fi[r][k] = frontPart.add(pos[r][k], nrm[r][k], (k == n ? 150 + halfWidth(y) : x) * TEX_SCALE, y * TEX_SCALE, ao);
                }
                if (k >= n || k == 0) {
                    double bx = k == 0 ? 150 + halfWidth(y) : (k == n ? 150 - halfWidth(y) : x);
                    bi[r][k] = backPart.add(pos[r][k], nrm[r][k], bx * TEX_SCALE, y * TEX_SCALE, ao);
                }
            }
        }
        for (int r = 0; r < rows - 1; r++) {
            double y = TOP_Y + r * step;
            for (int k = 0; k < n; k++) {
                if (cellVisible(ft, px[r][k], px[r][k + 1], y, step)) {
                    frontPart.triangles.add(new int[]{fi[r][k], fi[r][k + 1], fi[r + 1][k]});
                    frontPart.triangles.add(new int[]{fi[r][k + 1], fi[r + 1][k + 1], fi[r + 1][k]});
                }
            }
            for (int k = n; k < ring; k++) {
                int k2 = (k + 1) % ring;
                if (cellVisible(bt, px[r][k], px[r][k2], y, step)) {
                    backPart.triangles.add(new int[]{bi[r][k], bi[r][k2], bi[r + 1][k]});
                    backPart.triangles.add(new int[]{bi[r][k2], bi[r + 1][k2], bi[r + 1][k]});
                }
            }
        }
        return List.of(frontPart, backPart);
    }

    /** False only if the whole cell lies outside the piece (neck opening, below the hem). */
    private static boolean cellVisible(Texture tex, double xa, double xb, double y, double step) {
        double lo = Math.min(xa, xb), hi = Math.max(xa, xb);
        for (double fx = 0; fx <= 1.0; fx += 0.5) {
            for (double fy = 0; fy <= 1.0; fy += 0.5) {
                double x = lo + (hi - lo) * fx;
                if ((tex.sample(x * TEX_SCALE, (y + step * fy) * TEX_SCALE) >>> 24) > 0) {
                    return true;
                }
            }
        }
        // the side seam itself is always kept (its texels may be half transparent)
        return Math.abs(xa - 150) > 0.97 * halfWidth(y) || Math.abs(xb - 150) > 0.97 * halfWidth(y);
    }

    /**
     * The armhole opening as a loop of 3D points: down the front edge from the shoulder tip
     * to the armpit and up the back edge. side = +1 is the wearer's left (viewer's right).
     */
    private static List<double[]> armholeLoop(int side, int count) {
        List<double[]> loop = new ArrayList<>();
        int half = count / 2;
        for (int i = 0; i <= half; i++) {
            double y = ARM_TOP + (ARM_BOTTOM - ARM_TOP) * (0.5 - 0.5 * Math.cos(Math.PI * i / half));
            double x = 150 + side * halfWidth(y);
            loop.add(bodyPoint(x, y, true));
        }
        for (int i = half - 1; i >= 1; i--) {
            double y = ARM_TOP + (ARM_BOTTOM - ARM_TOP) * (0.5 - 0.5 * Math.cos(Math.PI * i / half));
            double xb = 150 - side * halfWidth(y); // back texture x of the same side
            loop.add(bodyPoint(xb, y, false));
        }
        return loop;
    }

    /** The hem as a closed loop: along the front hem curve and back along the back hem. */
    private static List<double[]> hemLoop() {
        List<double[]> loop = new ArrayList<>();
        int n = 60;
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            double x = 70 + 160 * t;
            double y = quad(ShirtPainter.HEM_Y, ShirtPainter.HEM_Y + 12, ShirtPainter.HEM_Y, t) - 0.6;
            loop.add(bodyPoint(x, Math.min(y, ShirtPainter.HEM_Y + 13), true));
        }
        for (int i = 1; i < n; i++) {
            double t = (double) i / n;
            double xb = 70 + 160 * t;
            double y = quad(ShirtPainter.HEM_Y, ShirtPainter.HEM_Y + 12, ShirtPainter.HEM_Y, t) - 0.6;
            loop.add(bodyPoint(xb, Math.min(y, ShirtPainter.HEM_Y + 13), false));
        }
        return loop;
    }

    /**
     * A sleeve. Its first ring is exactly the armhole opening of the body; along a curved
     * centre line it blends into a rounded tube, so sleeve and body join without a seam.
     * Returns the sleeve and the binding of its cuff.
     */
    private List<Part> sleeveParts(int id, PrintArea area, SleeveType type, int side) {
        Part part = new Part(id, area);
        boolean isLong = type == SleeveType.LONG;
        double length = ShirtPainter.sleeveLength(type);

        // the armhole, densely sampled
        List<double[]> arm = armholeLoop(side, 400);
        double[] c0 = new double[3];
        for (double[] p : arm) {
            c0 = add(c0, scale(p, 1.0 / arm.size()));
        }
        double[] tip = bodyPoint(150 + side * halfWidth(ARM_TOP), ARM_TOP, true);
        double[] pit = bodyPoint(150 + side * halfWidth(ARM_BOTTOM), ARM_BOTTOM, true);
        double[] armAxis = normalize(sub(tip, pit));                         // up along the armhole
        double[] out0 = normalize(cross(armAxis, new double[]{0, 0, 1}));    // across the armhole
        if (out0[0] * side < 0) {
            out0 = scale(out0, -1);
        }
        double[] down = isLong ? normalize(side * 0.16, -1, 0) : normalize(side * 0.5, -0.87, 0);
        double reach = isLong ? 180 : 70;
        double[] p0 = add(c0, scale(out0, 2));
        double[] p1 = add(p0, scale(out0, isLong ? 20 : 18));
        double[] p3 = add(add(p0, scale(out0, isLong ? 14 : 18)), scale(down, reach));
        double[] p2 = add(p3, scale(down, -reach * 0.55));
        double rB1 = isLong ? 12.5 : 25, rZ1 = isLong ? 11 : 21;
        double rB0 = 36, rZ0 = 24;

        // frame at the start, to find the angle of every armhole point
        double[] t0 = normalize(bezierTangent(p0, p1, p2, p3, 0));
        double[] b0 = normalize(side * -t0[1], side * t0[0], 0);
        double zDir = -side; // keeps prints readable (not mirrored), see the texture mapping
        int around = 56;
        double[][] armAt = new double[around + 1][];
        double[] angles = new double[arm.size()];
        for (int i = 0; i < arm.size(); i++) {
            double[] d = sub(arm.get(i), c0);
            angles[i] = Math.atan2(d[2] * zDir, dot(d, b0));
        }
        for (int i = 0; i <= around; i++) {
            double phi = ((double) i / around - 0.5) * 2 * Math.PI;
            armAt[i] = pointAtAngle(arm, angles, phi);
        }

        int along = isLong ? 70 : 26;
        double[][][] pos = new double[along + 1][around + 1][];
        for (int j = 0; j <= along; j++) {
            double t = (double) j / along;
            double[] centre = bezier(p0, p1, p2, p3, t);
            double[] tangent = normalize(bezierTangent(p0, p1, p2, p3, t));
            double[] b = normalize(side * -tangent[1], side * tangent[0], 0);
            double ease = smooth01(Math.min(1, t * 1.8));
            double rB = rB0 + (rB1 - rB0) * ease;
            double rZ = rZ0 + (rZ1 - rZ0) * ease;
            if (isLong) {
                rB *= 1 + 0.07 * bump(t, 0.55, 0.12);
            }
            double blend = smooth01(t / 0.32); // 0 = exactly the armhole, 1 = round sleeve
            for (int i = 0; i <= around; i++) {
                double u = (double) i / around;
                double phi = (u - 0.5) * 2 * Math.PI;
                double cos = Math.cos(phi);
                double sin = Math.sin(phi) * zDir;
                double under = 0.5 - 0.5 * cos;
                double wrinkle = 1 + under * blend * (isLong ? 0.03 * Math.sin(t * 62 + phi) * (0.4 + bump(t, 0.55, 0.15))
                        : 0.025 * Math.sin(t * 30 + phi * 0.5));
                double[] round = add(centre, new double[]{b[0] * cos * rB * wrinkle, b[1] * cos * rB * wrinkle, sin * rZ * wrinkle});
                pos[j][i] = add(scale(armAt[i], 1 - blend), scale(round, blend));
            }
        }
        // normals from the neighbours (around and along), pointing away from the centre line
        int[][] index = new int[along + 1][around + 1];
        for (int j = 0; j <= along; j++) {
            double[] centre = bezier(p0, p1, p2, p3, (double) j / along);
            for (int i = 0; i <= around; i++) {
                int ip = i == 0 ? around - 1 : i - 1;
                int in = i == around ? 1 : i + 1;
                double[] aroundT = sub(pos[j][in], pos[j][ip]);
                double[] alongT = sub(pos[Math.min(along, j + 1)][i], pos[Math.max(0, j - 1)][i]);
                double[] nn = normalize(cross(aroundT, alongT));
                if (dot(nn, sub(pos[j][i], j == 0 ? c0 : centre)) < 0) {
                    nn = scale(nn, -1);
                }
                double t = (double) j / along;
                double under = 0.5 - 0.5 * Math.cos(((double) i / around - 0.5) * 2 * Math.PI);
                double ao = 1 - 0.30 * Math.exp(-t * t / (2 * 0.07 * 0.07)) - 0.12 * under;
                index[j][i] = part.add(pos[j][i], nn, (double) i / around * PrintArea.SLEEVE_WIDTH * TEX_SCALE,
                        t * length * TEX_SCALE, ao);
            }
        }
        for (int j = 0; j < along; j++) {
            for (int i = 0; i < around; i++) {
                part.triangles.add(new int[]{index[j][i], index[j][i + 1], index[j + 1][i]});
                part.triangles.add(new int[]{index[j][i + 1], index[j + 1][i + 1], index[j + 1][i]});
            }
        }
        // binding around the cuff
        List<double[]> cuff = new ArrayList<>();
        for (int i = 0; i < around; i++) {
            cuff.add(pos[along][i]);
        }
        return List.of(part, tube(7, cuff, 1.5, 1.8, true));
    }

    /** The point of a closed loop at the given angle (interpolated between the two nearest samples). */
    private static double[] pointAtAngle(List<double[]> loop, double[] angles, double phi) {
        int n = loop.size();
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            double a = angles[i];
            double b = angles[j];
            double span = b - a;
            if (span > Math.PI) {
                span -= 2 * Math.PI;
            } else if (span < -Math.PI) {
                span += 2 * Math.PI;
            }
            double rel = phi - a;
            while (rel > Math.PI) {
                rel -= 2 * Math.PI;
            }
            while (rel < -Math.PI) {
                rel += 2 * Math.PI;
            }
            if (span != 0 && rel / span >= 0 && rel / span <= 1) {
                double t = rel / span;
                return add(scale(loop.get(i), 1 - t), scale(loop.get(j), t));
            }
        }
        // fallback: the nearest sample
        int best = 0;
        double bestDiff = 1e9;
        for (int i = 0; i < n; i++) {
            double d = Math.abs(Math.atan2(Math.sin(angles[i] - phi), Math.cos(angles[i] - phi)));
            if (d < bestDiff) {
                bestDiff = d;
                best = i;
            }
        }
        return loop.get(best);
    }

    /**
     * A round tube along a closed loop of points, used for the finished edges (hem, cuffs,
     * armholes of a sleeveless shirt) and the neck rib. radiusIn goes towards the middle of
     * the loop, radiusOther across it.
     */
    private Part tube(int id, List<double[]> points, double radiusIn, double radiusOther, boolean smoothLoop) {
        List<double[]> loop = smoothLoop ? smoothClosed(points, 2) : points;
        Part part = new Part(id, null);
        int m = loop.size();
        double[] centroid = new double[3];
        for (double[] p : loop) {
            centroid = add(centroid, scale(p, 1.0 / m));
        }
        int around = 10;
        int[][] index = new int[m + 1][around + 1];
        for (int i = 0; i <= m; i++) {
            double[] p = loop.get(i % m);
            double[] tangent = normalize(sub(loop.get((i + 1) % m), loop.get((i - 1 + m) % m)));
            double[] toCentre = sub(centroid, p);
            double[] inward = normalize(sub(toCentre, scale(tangent, dot(toCentre, tangent))));
            double[] other = normalize(cross(tangent, inward));
            for (int k = 0; k <= around; k++) {
                double a = (double) k / around * 2 * Math.PI;
                double[] dir = add(scale(inward, -Math.cos(a)), scale(other, Math.sin(a)));
                double[] pos = add(p, add(scale(inward, -Math.cos(a) * radiusIn), scale(other, Math.sin(a) * radiusOther)));
                index[i][k] = part.add(pos, normalize(dir), (double) i / m * 1023, (double) k / around * 15, 0.92);
            }
        }
        for (int i = 0; i < m; i++) {
            for (int k = 0; k < around; k++) {
                part.triangles.add(new int[]{index[i][k], index[i][k + 1], index[i + 1][k]});
                part.triangles.add(new int[]{index[i][k + 1], index[i + 1][k + 1], index[i + 1][k]});
            }
        }
        return part;
    }

    /** Chaikin smoothing of a closed polyline: rounds off corners. */
    private static List<double[]> smoothClosed(List<double[]> pts, int iterations) {
        List<double[]> cur = pts;
        for (int it = 0; it < iterations; it++) {
            List<double[]> next = new ArrayList<>();
            int n = cur.size();
            for (int i = 0; i < n; i++) {
                double[] a = cur.get(i);
                double[] b = cur.get((i + 1) % n);
                next.add(add(scale(a, 0.75), scale(b, 0.25)));
                next.add(add(scale(a, 0.25), scale(b, 0.75)));
            }
            cur = next;
        }
        return cur;
    }

    /** The neck rib: a ribbed tube around the neckline (polo: a folded collar). */
    private Part neckPart(int id, CollarType collar) {
        if (collar == CollarType.POLO) {
            return poloCollar(id);
        }
        List<double[]> loop = new ArrayList<>();
        int n = 60;
        for (int i = 0; i <= n; i++) {
            double[] q = frontNeckline(collar, (double) i / n);
            loop.add(bodyPoint(q[0], Math.max(q[1], TOP_Y) + 0.8, true));
        }
        for (int i = 1; i < n; i++) {
            double t = (double) i / n;
            loop.add(bodyPoint(quad(178, 150, 122, t), quad(30, 40, 30, t) + 0.8, false));
        }
        double rIn = collar == CollarType.NONE ? 1.0 : collar == CollarType.V_NECK ? 2.8 : 3.3;
        double rOther = collar == CollarType.NONE ? 1.3 : collar == CollarType.V_NECK ? 4.0 : 4.8;
        // a V-neck keeps its point, a round neck is smoothed
        return tube(id, loop, rIn, rOther, collar != CollarType.V_NECK);
    }

    /**
     * The polo collar: a strip that starts at the right side of the placket, runs around the
     * back of the neck and ends at the left side of the placket. Across the strip it stands
     * up from the neckline, folds over and falls down onto the shirt; at the front the flaps
     * are longer, which gives the typical collar points.
     */
    private Part poloCollar(int id) {
        Part part = new Part(id, null);
        List<double[]> base = new ArrayList<>();
        List<double[]> normals = new ArrayList<>();
        int n = 36;
        for (int i = 0; i <= n; i++) {                       // front, right of the placket
            double t = 0.62 + 0.38 * i / n;
            double[] q = frontNeckline(CollarType.POLO, t);
            base.add(bodyPoint(q[0], q[1] + 0.5, true));
            normals.add(bodyNormal(q[0], Math.max(q[1], 34), true));
        }
        for (int i = 1; i < 2 * n; i++) {                    // around the back
            double t = (double) i / (2 * n);
            double x = quad(178, 150, 122, t);
            double y = quad(30, 40, 30, t);
            base.add(bodyPoint(x, y + 0.5, false));
            normals.add(bodyNormal(x, Math.max(y, 34), false));
        }
        for (int i = 0; i <= n; i++) {                       // front, left of the placket
            double t = 0.38 * i / n;
            double[] q = frontNeckline(CollarType.POLO, t);
            base.add(bodyPoint(q[0], q[1] + 0.5, true));
            normals.add(bodyNormal(q[0], Math.max(q[1], 34), true));
        }
        double[] centroid = new double[3];
        for (double[] p : base) {
            centroid = add(centroid, scale(p, 1.0 / base.size()));
        }
        double[] upAxis = {0, 1, 0};
        int m = base.size();
        int across = 6;
        double[] aoAcross = {0.75, 0.9, 1.0, 1.0, 0.97, 0.9};
        int[][] index = new int[m][across];
        for (int i = 0; i < m; i++) {
            double s = (double) i / (m - 1);
            double[] b = base.get(i);
            double[] ns = normals.get(i);
            double[] out = sub(b, centroid);
            out[1] = 0;
            out = normalize(out);
            double tips = Math.max(smoothstep(0.16, 0.0, s), smoothstep(0.84, 1.0, s));
            double w = 14 + 11 * tips;                       // longer flaps at the collar points
            double[] p1 = add(b, add(scale(upAxis, 6.0), scale(out, 0.6)));
            double[] p2 = add(p1, add(scale(out, 2.4), scale(upAxis, 1.4)));
            double[] fall = normalize(add(add(scale(upAxis, -0.85), scale(out, 0.42)), scale(ns, 0.3)));
            double[] p3 = add(add(p2, scale(fall, w * 0.35)), scale(ns, 1.2));
            double[] p4 = add(add(p2, scale(fall, w * 0.72)), scale(ns, 2.0));
            double[] p5 = add(add(p2, scale(fall, w)), scale(ns, 2.3 + 2 * tips));
            double[][] section = {b, p1, p2, p3, p4, p5};
            for (int k = 0; k < across; k++) {
                index[i][k] = part.add(section[k], new double[]{0, 0, 1}, s * 1023, k / (double) (across - 1) * 15, aoAcross[k]);
            }
        }
        for (int i = 0; i < m - 1; i++) {
            for (int k = 0; k < across - 1; k++) {
                part.triangles.add(new int[]{index[i][k], index[i][k + 1], index[i + 1][k]});
                part.triangles.add(new int[]{index[i][k + 1], index[i + 1][k + 1], index[i + 1][k]});
            }
        }
        // normals from the strip itself (both sides are lit the same way)
        for (int i = 0; i < m; i++) {
            for (int k = 0; k < across; k++) {
                double[] v = part.vertices.get(index[i][k]);
                double[] along = sub(part.vertices.get(index[Math.min(m - 1, i + 1)][k]), part.vertices.get(index[Math.max(0, i - 1)][k]));
                double[] acrossT = sub(part.vertices.get(index[i][Math.min(across - 1, k + 1)]), part.vertices.get(index[i][Math.max(0, k - 1)]));
                double[] nn = normalize(cross(slice(along), slice(acrossT)));
                v[3] = nn[0];
                v[4] = nn[1];
                v[5] = nn[2];
            }
        }
        return part;
    }

    private static double[] slice(double[] v) {
        return new double[]{v[0], v[1], v[2]};
    }

    /** A point on the front neckline (t = 0 left end ... 1 right end), in pattern coordinates. */
    private static double[] frontNeckline(CollarType collar, double t) {
        return switch (collar) {
            case V_NECK -> t < 0.5
                    ? new double[]{122 + (150 - 122) * t * 2, 30 + (88 - 30) * t * 2}
                    : new double[]{150 + (178 - 150) * (t - 0.5) * 2, 88 - (88 - 30) * (t - 0.5) * 2};
            case ROUND -> new double[]{quad(122, 150, 178, t), quad(30, 76, 30, t)};
            case POLO -> new double[]{quad(122, 150, 178, t), quad(30, 62, 30, t)};
            default -> new double[]{quad(122, 150, 178, t), quad(30, 64, 30, t)};
        };
    }

    // ================================================================== rendering

    /**
     * Renders the shirt on the studio backdrop.
     *
     * @param yaw   rotation around the vertical axis in degrees (0 = front)
     * @param pitch tilt in degrees (positive = seen a little from above)
     * @param zoom  1 = fit the window
     */
    public Frame render(int width, int height, double yaw, double pitch, double zoom) {
        width = Math.max(1, width);
        height = Math.max(1, height);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        ShirtPainter.paintStudioBackground(g, width, height, backdrop);

        double modelHeight = fitTop - fitBottom;
        double scale = Math.min(height * 0.80 / modelHeight, width * 0.88 / (2 * fitRadius)) * zoom;
        // neckFocus moves the camera target from the middle of the shirt up to the back of the neck
        double centreY = (fitTop + fitBottom) / 2 * (1 - neckFocus) + NECK_FOCUS_Y * neckFocus;
        double cx = width / 2.0;
        double cy = height / 2.0;
        double f = scale * CAMERA_DISTANCE;
        double cyaw = Math.cos(Math.toRadians(yaw));
        double syaw = Math.sin(Math.toRadians(yaw));
        double cp = Math.cos(Math.toRadians(pitch));
        double sp = Math.sin(Math.toRadians(pitch));

        // soft shadow on the floor of the studio
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float shadowY = (float) (cy + (modelHeight / 2 + 22) * scale);
        float rx = (float) (fitRadius * 0.95 * scale);
        g.setPaint(new RadialGradientPaint(new Point2D.Float((float) cx, shadowY), rx,
                new float[]{0f, 0.6f, 1f}, new Color[]{new Color(0, 0, 0, 150), new Color(0, 0, 0, 60), new Color(0, 0, 0, 0)}));
        AffineTransform old = g.getTransform();
        g.translate(cx, shadowY);
        g.scale(1, 0.16);
        g.fill(new Ellipse2D.Double(-rx, -rx, 2 * rx, 2 * rx));
        g.setTransform(old);
        g.dispose();

        int[] color = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        float[] depth = new float[width * height];
        Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        int[] pick = new int[width * height];
        float[] pu = new float[width * height];
        float[] pv = new float[width * height];

        for (Part part : parts) {
            if (part.texture == null) {
                continue;
            }
            int n = part.vertices.size();
            double[] sx = new double[n], sy = new double[n], sz = new double[n];
            double[] nx = new double[n], ny = new double[n], nz = new double[n];
            for (int i = 0; i < n; i++) {
                double[] v = part.vertices.get(i);
                double x1 = v[0] * cyaw + v[2] * syaw;
                double z1 = -v[0] * syaw + v[2] * cyaw;
                double y1 = v[1] - centreY;
                double y2 = y1 * cp - z1 * sp;
                double z2 = y1 * sp + z1 * cp;
                double w = CAMERA_DISTANCE - z2;
                sx[i] = cx + f * x1 / w;
                sy[i] = cy - f * y2 / w;
                sz[i] = z2;
                double nx1 = v[3] * cyaw + v[5] * syaw;
                double nz1 = -v[3] * syaw + v[5] * cyaw;
                nx[i] = nx1;
                ny[i] = v[4] * cp - nz1 * sp;
                nz[i] = v[4] * sp + nz1 * cp;
            }
            for (int[] t : part.triangles) {
                drawTriangle(color, depth, pick, pu, pv, width, height, part, sx, sy, sz, nx, ny, nz, t[0], t[1], t[2]);
            }
        }
        return new Frame(image, pick, pu, pv, parts);
    }

    private void drawTriangle(int[] color, float[] depth, int[] pick, float[] pu, float[] pv, int width, int height,
                              Part part, double[] sx, double[] sy, double[] sz,
                              double[] nx, double[] ny, double[] nz, int a, int b, int c) {
        double x0 = sx[a], y0 = sy[a], x1 = sx[b], y1 = sy[b], x2 = sx[c], y2 = sy[c];
        double area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1e-9) {
            return;
        }
        int minX = (int) Math.max(0, Math.floor(Math.min(x0, Math.min(x1, x2))));
        int maxX = (int) Math.min(width - 1, Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = (int) Math.max(0, Math.floor(Math.min(y0, Math.min(y1, y2))));
        int maxY = (int) Math.min(height - 1, Math.ceil(Math.max(y0, Math.max(y1, y2))));
        if (minX > maxX || minY > maxY) {
            return;
        }
        double[] va = part.vertices.get(a), vb = part.vertices.get(b), vc = part.vertices.get(c);
        double inv = 1.0 / area;
        boolean ribPart = part.area == null;
        for (int py = minY; py <= maxY; py++) {
            double cyp = py + 0.5;
            for (int px = minX; px <= maxX; px++) {
                double cxp = px + 0.5;
                double w0 = ((x1 - cxp) * (y2 - cyp) - (x2 - cxp) * (y1 - cyp)) * inv;
                double w1 = ((x2 - cxp) * (y0 - cyp) - (x0 - cxp) * (y2 - cyp)) * inv;
                double w2 = 1 - w0 - w1;
                if (w0 < -1e-6 || w1 < -1e-6 || w2 < -1e-6) {
                    continue;
                }
                int idx = py * width + px;
                float z = (float) (w0 * sz[a] + w1 * sz[b] + w2 * sz[c]);
                // cheap early test (inside faces can only lose ties)
                if (z + OUTSIDE_BONUS <= depth[idx]) {
                    continue;
                }
                double u = w0 * va[6] + w1 * vb[6] + w2 * vc[6];
                double v = w0 * va[7] + w1 * vb[7] + w2 * vc[7];
                int texel = part.texture.sampleSmooth(u, v);
                if ((texel >>> 24) < 110) {
                    continue; // outside the piece (neck opening, armhole, ...)
                }
                double mx = w0 * nx[a] + w1 * nx[b] + w2 * nx[c];
                double my = w0 * ny[a] + w1 * ny[b] + w2 * ny[c];
                double mz = w0 * nz[a] + w1 * nz[b] + w2 * nz[c];
                double len = Math.sqrt(mx * mx + my * my + mz * mz);
                if (len > 0) {
                    mx /= len;
                    my /= len;
                    mz /= len;
                }
                double ao = w0 * va[8] + w1 * vb[8] + w2 * vc[8];
                boolean inside = mz < 0 && !ribPart;
                // where front and back meet (side seams, shoulders) the outside must win
                float effective = inside ? z : z + OUTSIDE_BONUS;
                if (effective <= depth[idx]) {
                    continue;
                }
                int rgb;
                if (inside) {
                    rgb = part.inside != null ? part.inside.sample(u, v)
                            : part.insideColor != 0 ? part.insideColor : insideRgb;
                    color[idx] = shadeInside(rgb, -mx, -my, -mz, ao);
                    pick[idx] = 0;
                } else {
                    color[idx] = shade(texel, mx, my, mz, ao);
                    pick[idx] = part.id;
                    pu[idx] = (float) u;
                    pv[idx] = (float) v;
                }
                depth[idx] = effective;
            }
        }
    }

    /** Height (3D y) the camera looks at when inspecting the inside label. */
    private static final double NECK_FOCUS_Y = 180 - 52;

    /**
     * Key light: angle in degrees (0 = from the upper left, positive turns it to the right),
     * brightness (1 = normal) and fabric sheen (1 = normal).
     */
    public void setLighting(double angleDegrees, double brightness, double sheen) {
        double a = Math.toRadians(angleDegrees);
        double x = KEY[0] * Math.cos(a) + KEY[2] * Math.sin(a);
        double z = -KEY[0] * Math.sin(a) + KEY[2] * Math.cos(a);
        key = normalize(x, KEY[1], Math.max(0.05, z));
        lightGain = Math.max(0.2, Math.min(2.0, brightness));
        sheenGain = Math.max(0, Math.min(3.0, sheen));
    }

    /** Colour of the studio backdrop, or null for the default dark studio. */
    public void setBackdrop(Color color) {
        backdrop = color;
    }

    /** 0 = look at the middle of the shirt, 1 = at the back of the neck (inside label). */
    public void setNeckFocus(double focus) {
        neckFocus = Math.max(0, Math.min(1, focus));
    }

    /** Studio lighting for the outside of the shirt. */
    private int shade(int rgb, double nx, double ny, double nz, double ao) {
        if (nz < 0) { // a rib seen from behind etc.
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        double[] kl = this.key;
        double key = wrap(nx * kl[0] + ny * kl[1] + nz * kl[2], 0.35);
        double fill = wrap(nx * FILL[0] + ny * FILL[1] + nz * FILL[2], 0.5);
        double sky = 0.5 + 0.5 * ny;                       // light from above, darker from below
        double ambient = 0.17 + 0.12 * sky;
        double light = (ambient + 0.86 * key + 0.2 * fill) * (0.5 + 0.5 * ao) * lightGain;
        double rim = Math.pow(1 - Math.max(0, nz), 3) * sheen * sheenGain; // soft cloth fuzz at the silhouette
        double[] h = normalize(kl[0], kl[1], kl[2] + 1);
        double spec = specular * Math.pow(Math.max(0, nx * h[0] + ny * h[1] + nz * h[2]), specularPower) * ao;
        int r = (rgb >> 16) & 0xFF, gr = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return pack(r * light + (r * 0.8 + 30) * rim + 255 * spec,
                gr * light + (gr * 0.8 + 30) * rim + 255 * spec,
                b * light + (b * 0.8 + 30) * rim + 255 * spec);
    }

    /** The inside is lit only by light that comes in through the openings. */
    private int shadeInside(int rgb, double nx, double ny, double nz, double ao) {
        double light = (0.46 + 0.34 * wrap(nx * key[0] + ny * key[1] + nz * key[2], 0.6)) * (0.66 + 0.34 * ao) * lightGain;
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        return pack(r * light, g * light, b * light);
    }

    /** "Wrapped" diffuse light: softer than plain Lambert, typical for cloth. */
    private static double wrap(double nDotL, double w) {
        return Math.max(0, (nDotL + w) / (1 + w));
    }

    private static int pack(double r, double g, double b) {
        return (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    // ================================================================== small math helpers

    private static int clamp(double v) {
        return v < 0 ? 0 : v > 255 ? 255 : (int) v;
    }

    private static double smoothstep(double a, double b, double x) {
        return smooth01((x - a) / (b - a));
    }

    private static double smooth01(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static double bump(double x, double centre, double width) {
        double d = (x - centre) / width;
        return Math.exp(-d * d);
    }

    private static double quad(double a, double b, double c, double t) {
        double u = 1 - t;
        return u * u * a + 2 * u * t * b + t * t * c;
    }

    /** Smooth value noise between -1 and 1. */
    private static double noise(double x, double y) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        double xf = x - xi;
        double yf = y - yi;
        double u = xf * xf * (3 - 2 * xf);
        double v = yf * yf * (3 - 2 * yf);
        double a = hash(xi, yi), b = hash(xi + 1, yi), c = hash(xi, yi + 1), d = hash(xi + 1, yi + 1);
        return (a + (b - a) * u) + ((c + (d - c) * u) - (a + (b - a) * u)) * v;
    }

    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 32767.5 - 1;
    }

    private static double[] bezier(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
        double u = 1 - t;
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) {
            r[i] = u * u * u * p0[i] + 3 * u * u * t * p1[i] + 3 * u * t * t * p2[i] + t * t * t * p3[i];
        }
        return r;
    }

    private static double[] bezierTangent(double[] p0, double[] p1, double[] p2, double[] p3, double t) {
        double u = 1 - t;
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) {
            r[i] = 3 * u * u * (p1[i] - p0[i]) + 6 * u * t * (p2[i] - p1[i]) + 3 * t * t * (p3[i] - p2[i]);
        }
        return r;
    }

    static double[] normalize(double x, double y, double z) {
        double len = Math.sqrt(x * x + y * y + z * z);
        return len == 0 ? new double[]{0, 0, 1} : new double[]{x / len, y / len, z / len};
    }

    private static double[] normalize(double[] a) {
        return normalize(a[0], a[1], a[2]);
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] add(double[] a, double[] b) {
        return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] scale(double[] a, double s) {
        return new double[]{a[0] * s, a[1] * s, a[2] * s};
    }
}
