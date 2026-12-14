package com.clothcraft.ui;

import com.clothcraft.model.CollarType;
import com.clothcraft.model.ColorZone;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SideSeam;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/**
 * Draws the flat pieces of the shirt with Graphics2D, layer by layer:
 * fabric color, fabric texture, collar, pockets and the prints of each piece.
 * <p>
 * The same drawings are used twice: the editor shows them as sewing-pattern pieces,
 * and the 3D view wraps them around the shirt as textures. So a print always
 * appears in exactly the same place in both views.
 * <p>
 * Front and back use the shirt coordinates ({@link Shirt#WIDTH} x {@link Shirt#HEIGHT});
 * a sleeve uses its own piece coordinates (see {@link PrintArea}).
 */
public final class ShirtPainter {

    static final Color OUTLINE = new Color(40, 44, 42, 150);
    static final Color SELECTION = new Color(0xA78BFA);
    private static final AffineTransform MIRROR = new AffineTransform(-1, 0, 0, 1, Shirt.WIDTH, 0);


    /** Height of the hem at the side seams (a T-shirt is about 1.4 times as long as wide). */
    public static final double HEM_Y = 262;

    private ShirtPainter() {
    }

    // ------------------------------------------------------------------ shapes

    /** The front piece. The neckline depends on the collar. */
    public static Shape frontShape(CollarType collar) {
        Path2D p = new Path2D.Double();
        p.moveTo(122, 30);
        switch (collar) {
            case V_NECK -> {
                p.lineTo(150, 88);
                p.lineTo(178, 30);
            }
            case ROUND -> p.quadTo(150, 76, 178, 30);
            case POLO -> p.quadTo(150, 62, 178, 30);
            default -> p.quadTo(150, 64, 178, 30);
        }
        addBodySides(p);
        return p;
    }

    /** The back piece: the neckline is much higher than at the front. */
    public static Shape backShape() {
        Path2D p = new Path2D.Double();
        p.moveTo(122, 30);
        p.quadTo(150, 40, 178, 30);
        addBodySides(p);
        return p;
    }

    private static void addBodySides(Path2D p) {
        p.lineTo(212, 42);                      // shoulder
        p.curveTo(207, 70, 213, 100, 222, 118); // armhole
        p.lineTo(230, HEM_Y);                   // side seam
        p.quadTo(150, HEM_Y + 12, 70, HEM_Y);   // hem (slightly curved)
        p.lineTo(78, 118);
        p.curveTo(87, 100, 93, 70, 88, 42);
        p.closePath();
    }

    /** Length of the sleeve piece in shirt units. */
    public static double sleeveLength(SleeveType type) {
        return type == SleeveType.LONG ? PrintArea.SLEEVE_LONG_LENGTH : PrintArea.SLEEVE_SHORT_LENGTH;
    }

    /** The flat sleeve piece: a curved cap on top, straight (short) or tapered (long). */
    public static Shape sleevePieceShape(SleeveType type) {
        double w = PrintArea.SLEEVE_WIDTH;
        double len = sleeveLength(type);
        double cap = 18;
        double inset = type == SleeveType.LONG ? 18 : 4;
        Path2D p = new Path2D.Double();
        p.moveTo(0, cap);
        p.curveTo(w * 0.16, 3, w * 0.32, 0, w / 2, 0);
        p.curveTo(w * 0.68, 0, w * 0.84, 3, w, cap);
        p.lineTo(w - inset, len);
        p.lineTo(inset, len);
        p.closePath();
        return p;
    }

    static Shape pocketShape(double x) {
        Path2D p = new Path2D.Double();
        p.moveTo(x, 96);
        p.lineTo(x + 32, 96);
        p.lineTo(x + 32, 126);
        p.lineTo(x + 16, 134);
        p.lineTo(x, 126);
        p.closePath();
        return p;
    }

    // ------------------------------------------------------------------ pieces

    /** Front piece: fabric, collar, pockets and the front prints. */
    public static void paintFront(Graphics2D g, Shirt shirt) {
        paintFront(g, shirt, true);
    }

    /**
     * @param flatCollar false for the 3D textures: the round / V neck rib is then a real
     *                   3D part and must not be painted on the fabric as well
     */
    public static void paintFront(Graphics2D g, Shirt shirt, boolean flatCollar) {
        hints(g);
        Color base = new Color(shirt.getColorRgb());
        Shape body = frontShape(shirt.getCollar());
        fill(g, body, base, shirt);
        paintHemBand(g, shirt, body);
        paintHemStitch(g, new Color(shirt.getZoneColorRgb(ColorZone.HEM)));
        Color trim = new Color(shirt.getZoneColorRgb(ColorZone.COLLAR));
        if (flatCollar) {
            paintCollar(g, shirt, trim);
        } else if (shirt.getCollar() == CollarType.POLO) {
            paintPlacket(g, shirt, trim); // the collar itself is a 3D part
        }
        paintPockets(g, shirt, base);
        paintPrints(g, shirt, PrintArea.FRONT, body);
    }

    /** Back piece: fabric, back collar and the back prints. */
    public static void paintBack(Graphics2D g, Shirt shirt) {
        paintBack(g, shirt, true);
    }

    public static void paintBack(Graphics2D g, Shirt shirt, boolean flatCollar) {
        hints(g);
        Color base = new Color(shirt.getColorRgb());
        Shape body = backShape();
        fill(g, body, base, shirt);
        paintHemBand(g, shirt, body);
        paintHemStitch(g, new Color(shirt.getZoneColorRgb(ColorZone.HEM)));
        if (flatCollar) {
            Shape neck = curve(122, 30, 150, 40, 178, 30);
            Color trim = new Color(shirt.getZoneColorRgb(ColorZone.COLLAR));
            switch (shirt.getCollar()) {
                case ROUND, V_NECK -> band(g, neck, 6f, shade(trim, shirt.getZoneColorOverride(ColorZone.COLLAR) != null ? 0.97 : 0.86));
                case POLO -> band(g, neck, 12f, shade(trim, 0.95));
                default -> {
                }
            }
        }
        paintPrints(g, shirt, PrintArea.BACK, body);
    }

    // ------------------------------------------------------------------ inside neck label

    /** The inside label piece (in back coordinates seen from the inside). */
    public static Shape labelShape() {
        return new RoundRectangle2D.Double(PrintArea.LABEL_LEFT, PrintArea.LABEL_TOP,
                PrintArea.LABEL_WIDTH, PrintArea.LABEL_HEIGHT, 6, 6);
    }

    /** Colour of the inner side of the fabric. */
    public static Color insideColor(Shirt shirt) {
        return shade(new Color(shirt.getColorRgb()), 0.92);
    }

    /**
     * The "Back – inside" piece for the editor: the inner fabric below the back neck with
     * the neck rib seen from inside, and the label prints (or the default woven label).
     */
    public static void paintInsideLabel(Graphics2D g, Shirt shirt, Shape piece) {
        hints(g);
        fill(g, piece, insideColor(shirt), shirt);
        Shape oldClip = g.getClip();
        g.clip(piece);
        g.setColor(new Color(shirt.getZoneColorRgb(ColorZone.COLLAR)));
        g.fill(new Rectangle2D.Double(PrintArea.LABEL_LEFT, PrintArea.LABEL_TOP - 4, PrintArea.LABEL_WIDTH, 6)); // neck tape
        g.setClip(oldClip);
        paintLabelContent(g, shirt);
    }

    /** The label prints, clipped to the label piece, or the default woven label when there are none. */
    public static void paintLabelContent(Graphics2D g, Shirt shirt) {
        if (shirt.getStickers(PrintArea.LABEL).isEmpty()) {
            paintDefaultLabel(g);
        } else {
            paintPrints(g, shirt, PrintArea.LABEL, labelShape());
        }
    }

    /** A small woven label sewn below the neck, used until the customer designs their own. */
    static void paintDefaultLabel(Graphics2D g) {
        Shape label = new RoundRectangle2D.Double(136, 39, 28, 13, 2, 2);
        g.setColor(new Color(0xF4F1EA));
        g.fill(label);
        g.setColor(new Color(0, 0, 0, 50));
        g.setStroke(new BasicStroke(0.4f));
        g.draw(label);
        g.setColor(Theme.ACCENT_DARK);
        g.setFont(new Font("SansSerif", Font.BOLD, 4));
        java.awt.FontMetrics fm = g.getFontMetrics();
        g.drawString("ClothCraft", 150 - fm.stringWidth("ClothCraft") / 2f, 45);
        g.setFont(new Font("SansSerif", Font.PLAIN, 3));
        fm = g.getFontMetrics();
        g.setColor(new Color(0x6A726E));
        g.drawString("100% design", 150 - fm.stringWidth("100% design") / 2f, 49.5f);
    }

    /** Top edge of the bottom hem strip (about 4 cm above the curved hem). */
    static Shape hemBandArea() {
        Path2D p = new Path2D.Double();
        p.moveTo(40, HEM_Y - 13);
        p.quadTo(150, HEM_Y - 1, 260, HEM_Y - 13);
        p.lineTo(260, HEM_Y + 40);
        p.lineTo(40, HEM_Y + 40);
        p.closePath();
        return p;
    }

    /** The bottom hem strip in its own colour (only painted when the hem has a colour of its own). */
    private static void paintHemBand(Graphics2D g, Shirt shirt, Shape body) {
        Integer own = shirt.getZoneColorOverride(ColorZone.HEM);
        if (own == null) {
            return;
        }
        java.awt.geom.Area band = new java.awt.geom.Area(body);
        band.intersect(new java.awt.geom.Area(hemBandArea()));
        fill(g, band, new Color(own), shirt);
        g.setColor(new Color(0, 0, 0, 40));
        g.setStroke(new BasicStroke(0.7f));
        Shape oldClip = g.getClip();
        g.clip(body);
        g.draw(curve(40, HEM_Y - 13, 150, HEM_Y - 1, 260, HEM_Y - 13));
        g.setClip(oldClip);
    }

    /** Twin-needle stitching just above the hem, like on a real T-shirt. */
    private static void paintHemStitch(Graphics2D g, Color base) {
        g.setColor(stitchColor(base));
        g.setStroke(new BasicStroke(0.55f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{1.8f, 1.2f}, 0f));
        double h = HEM_Y;
        g.draw(curve(70.6, h - 8, 150, h + 4, 229.4, h - 8));
        g.draw(curve(70.4, h - 11, 150, h + 1, 229.6, h - 11));
        g.setColor(new Color(0, 0, 0, 22));
        g.setStroke(new BasicStroke(0.8f));
        g.draw(curve(70.3, h - 4.5, 150, h + 7.5, 229.7, h - 4.5));
    }

    /** Thread colour: a little darker (or lighter on very dark fabric) than the shirt. */
    static Color stitchColor(Color base) {
        double lum = (0.299 * base.getRed() + 0.587 * base.getGreen() + 0.114 * base.getBlue()) / 255;
        return lum < 0.25 ? new Color(255, 255, 255, 60) : new Color(0, 0, 0, 70);
    }

    /**
     * A sleeve. If {@code shape} is null the whole rectangle is painted
     * (used for the 3D texture), otherwise only the pattern piece.
     */
    public static void paintSleeve(Graphics2D g, Shirt shirt, PrintArea sleeve, Shape shape) {
        hints(g);
        Color base = new Color(shirt.getSleeveColorRgb());
        Color trim = new Color(shirt.getZoneColorRgb(ColorZone.CUFFS));
        double len = sleeveLength(shirt.getSleeves());
        Shape area = shape != null ? shape : new Rectangle2D.Double(0, 0, PrintArea.SLEEVE_WIDTH, len);
        fill(g, area, shade(base, 0.97), shirt);
        // cuff band at the end of the sleeve
        Shape oldClip = g.getClip();
        g.clip(area);
        g.setColor(shade(trim, shirt.getZoneColorOverride(ColorZone.CUFFS) == null ? 0.9 : 1.0));
        g.fill(new Rectangle2D.Double(0, len - 7, PrintArea.SLEEVE_WIDTH, 7));
        g.setColor(stitchColor(base));
        g.setStroke(new BasicStroke(0.55f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{1.8f, 1.2f}, 0f));
        g.draw(new java.awt.geom.Line2D.Double(0, len - 9.5, PrintArea.SLEEVE_WIDTH, len - 9.5));
        g.draw(new java.awt.geom.Line2D.Double(0, len - 12.5, PrintArea.SLEEVE_WIDTH, len - 12.5));
        g.setClip(oldClip);
        paintPrints(g, shirt, sleeve, area);
    }

    /** Draws the prints of one area, clipped to the piece. */
    static void paintPrints(Graphics2D g, Shirt shirt, PrintArea area, Shape clip) {
        Shape oldClip = g.getClip();
        g.clip(clip);
        for (Sticker s : shirt.getStickers(area)) {
            paintSticker(g, s);
        }
        g.setClip(oldClip);
        if (area.isBody()) {
            paintWrappedPrints(g, shirt, area, clip);
        }
    }

    /**
     * The parts of the other body piece's prints that cross a side seam: they continue on
     * this piece (see {@link SideSeam}), so a print can go round the side of the shirt.
     */
    private static void paintWrappedPrints(Graphics2D g, Shirt shirt, PrintArea area, Shape clip) {
        for (Sticker s : shirt.getStickers(area.opposite())) {
            int side = seamSide(s);
            if (side == 0) {
                continue;
            }
            Graphics2D w = (Graphics2D) g.create();
            w.clip(clip);
            // only below the armpit (above it the sides are open armholes), on the matching side
            w.clip(new Rectangle2D.Double(side < 0 ? 150 : 0, SideSeam.ARMPIT_Y, 150, Shirt.HEIGHT));
            w.transform(wrapTransform(side));
            paintSticker(w, s);
            w.dispose();
        }
    }

    /** -1 if the print crosses the left side seam, +1 for the right one, 0 if it crosses none. */
    static int seamSide(Sticker s) {
        if (!s.getArea().isBody() || !s.isWrapAllowed()) {
            return 0;
        }
        Rectangle2D r = stickerBounds(s);
        double hw = SideSeam.halfWidth(r.getMinY());
        if (r.getMaxY() < SideSeam.ARMPIT_Y) {
            return 0;
        }
        if (r.getMinX() < 150 - hw) {
            return -1;
        }
        if (r.getMaxX() > 150 + hw) {
            return 1;
        }
        return 0;
    }

    /**
     * Maps the other piece's coordinates onto this one for a print that crosses the left (-1)
     * or right (+1) seam of its own piece: x' = x ± 2 · halfWidth(y), a shear.
     */
    static AffineTransform wrapTransform(int side) {
        double[] c = SideSeam.shiftCoefficients();
        double sign = side < 0 ? 1 : -1;
        return new AffineTransform(1, 0, sign * c[0], 1, sign * c[1], 0);
    }

    static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    static void fill(Graphics2D g, Shape shape, Color color, Shirt shirt) {
        g.setColor(color);
        g.fill(shape);
        Shape oldClip = g.getClip();
        g.clip(shape);
        shirt.getFabric().paintTexture(g, shape.getBounds2D());
        g.setClip(oldClip);
    }

    static Color shade(Color c, double factor) {
        return new Color(clamp(c.getRed() * factor), clamp(c.getGreen() * factor), clamp(c.getBlue() * factor));
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    private static Shape curve(double x1, double y1, double cx, double cy, double x2, double y2) {
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1);
        p.quadTo(cx, cy, x2, y2);
        return p;
    }

    private static void paintCollar(Graphics2D g, Shirt shirt, Color base) {
        Color band = shade(base, 0.86);
        BasicStroke outline = new BasicStroke(0.9f);
        switch (shirt.getCollar()) {
            case ROUND -> band(g, curve(122, 30, 150, 76, 178, 30), 7f, band);
            case V_NECK -> {
                Path2D v = new Path2D.Double();
                v.moveTo(122, 30);
                v.lineTo(150, 88);
                v.lineTo(178, 30);
                band(g, v, 6f, band);
            }
            case POLO -> {
                paintPlacket(g, shirt, base);
                Path2D leftFlap = new Path2D.Double();
                leftFlap.moveTo(120, 27);
                leftFlap.lineTo(149, 50);
                leftFlap.lineTo(132, 72);
                leftFlap.lineTo(108, 40);
                leftFlap.closePath();
                for (Shape flap : new Shape[]{leftFlap, MIRROR.createTransformedShape(leftFlap)}) {
                    g.setColor(new Color(0, 0, 0, 30));
                    g.fill(AffineTransform.getTranslateInstance(0, 2.5).createTransformedShape(flap));
                    fill(g, flap, shade(base, 0.97), shirt);
                    g.setColor(OUTLINE);
                    g.draw(flap);
                }
            }
            default -> {
                // NONE: raw cut neckline
            }
        }
    }

    /** The button placket of a polo shirt. */
    private static void paintPlacket(Graphics2D g, Shirt shirt, Color base) {
        BasicStroke outline = new BasicStroke(0.9f);
        Shape placket = new RoundRectangle2D.Double(144, 46, 12, 62, 3, 3);
        fill(g, placket, shade(base, 0.86), shirt);
        g.setColor(OUTLINE);
        g.setStroke(outline);
        g.draw(placket);
        for (int i = 0; i < 3; i++) {
            Shape button = new Ellipse2D.Double(147.6, 58 + i * 17, 4.8, 4.8);
            g.setColor(new Color(0xF3F1EC));
            g.fill(button);
            g.setColor(OUTLINE);
            g.draw(button);
        }
    }

    private static void band(Graphics2D g, Shape path, float width, Color color) {
        Shape band = new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND).createStrokedShape(path);
        g.setColor(color);
        g.fill(band);
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke(0.8f));
        g.draw(band);
    }

    private static void paintPockets(Graphics2D g, Shirt shirt, Color base) {
        if (shirt.getPocket() == PocketOption.NONE) {
            return;
        }
        paintPocket(g, 168, base, shirt); // the wearer's left chest is on the viewer's right
        if (shirt.getPocket() == PocketOption.BOTH) {
            paintPocket(g, 100, base, shirt);
        }
    }

    private static void paintPocket(Graphics2D g, double x, Color base, Shirt shirt) {
        Shape pocket = pocketShape(x);
        g.setColor(new Color(0, 0, 0, 30));
        g.fill(AffineTransform.getTranslateInstance(0.8, 1.6).createTransformedShape(pocket));
        fill(g, pocket, shade(base, 0.95), shirt);
        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke(0.9f));
        g.draw(pocket);
        g.setStroke(new BasicStroke(0.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{2f, 1.6f}, 0f));
        AffineTransform inner = AffineTransform.getTranslateInstance(x + 16, 113);
        inner.scale(0.82, 0.82);
        inner.translate(-x - 16, -113);
        g.draw(inner.createTransformedShape(pocket));
    }

    static void paintSticker(Graphics2D g, Sticker s) {
        Rectangle2D r = stickerBounds(s);
        // pick an image size that fits the pixels it will cover (sharp and smooth at every zoom)
        AffineTransform dev = g.getTransform();
        double devScale = Math.hypot(dev.getScaleX(), dev.getShearY());
        BufferedImage image = StickerImages.imageForWidth(s, r.getWidth() * devScale);
        if (image != null) {
            AffineTransform at = new AffineTransform();
            at.translate(r.getX(), r.getY());
            at.scale(r.getWidth() / image.getWidth(), r.getHeight() / image.getHeight());
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.95f * s.getOpacity() / 100f));
            g.drawImage(image, at, null);
            g.setComposite(old);
        } else {
            g.setColor(new Color(200, 200, 200, 200));
            g.fill(r);
        }
    }

    /** The rectangle a print covers in its area's coordinates (keeps the image's aspect ratio). */
    public static Rectangle2D stickerBounds(Sticker s) {
        double w = Sticker.BASE_WIDTH * s.getScale() * StickerImages.widthFactor(s);
        double h = w;
        BufferedImage image = StickerImages.imageFor(s);
        if (image != null && image.getWidth() > 0) {
            h = w * image.getHeight() / image.getWidth();
        }
        return new Rectangle2D.Double(s.getX() - w / 2, s.getY() - h / 2, w, h);
    }

    // ------------------------------------------------------------------ backdrop

    /**
     * The 3D studio: a dark backdrop with a soft spotlight behind the shirt, a faint
     * violet / pink glow and a floor that fades into the dark, like a product photo.
     */
    public static void paintStudioBackground(Graphics2D g, int w, int h) {
        paintStudioBackground(g, w, h, null);
    }

    /** The studio with a backdrop colour of the user's choice (null = the default dark studio). */
    public static void paintStudioBackground(Graphics2D g, int w, int h, Color backdrop) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color top = backdrop == null ? Theme.STUDIO_TOP : backdrop;
        Color bottom = backdrop == null ? Theme.STUDIO_BOTTOM : shade(backdrop, 0.42);
        g.setPaint(new GradientPaint(0, 0, top, 0, h, bottom));
        g.fillRect(0, 0, w, h);
        float r = Math.max(w, h) * 0.55f;
        // spotlight behind the shirt
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w / 2f, h * 0.40f), r,
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(255, 255, 255, 46), new Color(255, 255, 255, 10), new Color(255, 255, 255, 0)}));
        g.fillRect(0, 0, w, h);
        // coloured glows in two corners
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.08f, h * 0.95f), r * 0.9f,
                new float[]{0f, 1f}, new Color[]{new Color(139, 92, 246, 55), new Color(139, 92, 246, 0)}));
        g.fillRect(0, 0, w, h);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(w * 0.95f, h * 0.05f), r * 0.8f,
                new float[]{0f, 1f}, new Color[]{new Color(236, 72, 153, 34), new Color(236, 72, 153, 0)}));
        g.fillRect(0, 0, w, h);
        // a soft horizon where the floor starts
        float floor = h * 0.80f;
        g.setPaint(new GradientPaint(0, floor - h * 0.06f, new Color(0, 0, 0, 0), 0, floor + h * 0.06f, new Color(0, 0, 0, 70)));
        g.fillRect(0, (int) (floor - h * 0.06f), w, (int) (h * 0.26f));
    }
}
