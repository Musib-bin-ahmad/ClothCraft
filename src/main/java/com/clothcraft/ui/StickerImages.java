package com.clothcraft.ui;

import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a sticker into the image that is drawn on the shirt:
 * <ul>
 *     <li>image stickers are loaded with {@link ImageLoader};</li>
 *     <li>if the sticker has an ink color, the image is used as a mask and recolored;</li>
 *     <li>text stickers are rendered from their text.</li>
 * </ul>
 * Results are cached (HashMap) because painting happens many times per second while dragging.
 */
public final class StickerImages {

    /** Recently used images (least recently used ones are dropped, so typing text does not fill the memory). */
    private static final Map<String, BufferedImage> CACHE = new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > 160;
        }
    };
    /** Text is drawn this many pixels high per line, so it stays sharp when zoomed in. */
    static final float TEXT_PX = 220f;
    private static final Font TEXT_FONT = pickTextFont();

    private StickerImages() {
    }

    /**
     * The image to draw for the sticker (already rotated / mirrored), or null if its file
     * cannot be read.
     */
    public static synchronized BufferedImage imageFor(Sticker sticker) {
        BufferedImage base = baseImage(sticker);
        if (base == null || !sticker.isTransformed()) {
            return base;
        }
        String key = baseKey(sticker) + "|rot" + sticker.getRotation() + "|" + sticker.isFlippedH() + sticker.isFlippedV() + "|st" + sticker.getStretch();
        BufferedImage cached = CACHE.get(key);
        if (cached == null) {
            cached = transform(base, sticker.getRotation(), sticker.isFlippedH(), sticker.isFlippedV(), sticker.getStretch());
            CACHE.put(key, cached);
        }
        return cached;
    }

    /**
     * How much wider the drawn (rotated) image is than the print itself, so that a rotated
     * print keeps its real size: 1 when not rotated.
     */
    public static synchronized double widthFactor(Sticker sticker) {
        BufferedImage base = baseImage(sticker);
        BufferedImage shown = imageFor(sticker);
        return base == null || shown == null ? 1 : (double) shown.getWidth() / base.getWidth();
    }

    /**
     * The print's image for drawing about {@code targetWidth} pixels wide: big images are
     * halved step by step first (much smoother than shrinking a 2000 px text in one go).
     */
    public static synchronized BufferedImage imageForWidth(Sticker sticker, double targetWidth) {
        if (ImageLoader.isVector(sticker.getImagePath())) {
            return vectorForWidth(sticker, targetWidth);
        }
        BufferedImage full = imageFor(sticker);
        if (full == null || targetWidth <= 0 || full.getWidth() <= targetWidth * 2) {
            return full;
        }
        int level = 0;
        int w = full.getWidth();
        while (w / 2 >= targetWidth * 1.5 && w > 32) {
            w /= 2;
            level++;
        }
        if (level == 0) {
            return full;
        }
        String key = baseKey(sticker) + "|rot" + sticker.getRotation() + "|" + sticker.isFlippedH() + sticker.isFlippedV() + "|st" + sticker.getStretch()
                + "|mip" + level;
        BufferedImage cached = CACHE.get(key);
        if (cached == null) {
            cached = full;
            for (int i = 0; i < level; i++) {
                cached = half(cached);
            }
            CACHE.put(key, cached);
        }
        return cached;
    }

    /**
     * Vector prints are drawn fresh for the size they are shown at (rounded up to a power
     * of two), so they are sharp at every zoom – no pixels to enlarge.
     */
    private static BufferedImage vectorForWidth(Sticker sticker, double targetWidth) {
        int px = 128;
        while (px < targetWidth * 1.25 && px < 8192) {
            px *= 2;
        }
        String key = baseKey(sticker) + "|rot" + sticker.getRotation() + "|" + sticker.isFlippedH() + sticker.isFlippedV() + "|st" + sticker.getStretch()
                + "|vec" + px;
        BufferedImage cached = CACHE.get(key);
        if (cached == null) {
            try {
                com.clothcraft.service.VectorArt art = ImageLoader.vector(sticker.getImagePath());
                // the base image decides the print's proportions: render the same box, only sharper
                BufferedImage base = art.render(px, sticker.getTintRgb());
                cached = sticker.isTransformed()
                        ? transform(base, sticker.getRotation(), sticker.isFlippedH(), sticker.isFlippedV(), sticker.getStretch()) : base;
            } catch (java.io.IOException e) {
                return imageFor(sticker);
            }
            CACHE.put(key, cached);
        }
        return cached;
    }

    private static BufferedImage half(BufferedImage src) {
        int w = Math.max(1, src.getWidth() / 2), h = Math.max(1, src.getHeight() / 2);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** The picture of the print before rotation and mirroring (its pixels are the print's resolution). */
    public static synchronized BufferedImage baseImage(Sticker sticker) {
        Integer ink = sticker.getTintRgb();
        String key = baseKey(sticker);
        BufferedImage cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        BufferedImage result;
        if (sticker instanceof TextSticker text) {
            result = renderText(text, ink == null ? 0xFFFFFF : ink);
        } else {
            if (ImageLoader.isVector(sticker.getImagePath())) {
                try {
                    result = ImageLoader.vector(sticker.getImagePath()).render(ImageLoader.VECTOR_PIXELS, ink);
                } catch (java.io.IOException e) {
                    return null;
                }
                CACHE.put(key, result);
                return result;
            }
            BufferedImage source = ImageLoader.loadOrNull(sticker.getImagePath());
            if (source == null) {
                return null;
            }
            result = ink == null ? source : tint(source, ink);
        }
        CACHE.put(key, result);
        return result;
    }

    private static String baseKey(Sticker sticker) {
        String key = sticker.getImagePath() + "|" + sticker.getTintRgb();
        if (sticker instanceof TextSticker t) {
            key = "text|" + t.getText() + "|" + sticker.getTintRgb() + "|" + t.getFontName() + "|" + t.isBold() + "|"
                    + t.isItalic() + "|" + t.isUpperCase() + "|" + t.getOutlineRgb() + "|" + t.isArched()
                    + "|" + t.getAlign() + "|" + t.getLineSpacing() + "|" + t.getRuns();
        }
        return key;
    }

    /** Rotates (clockwise, degrees) and mirrors an image; the result is just big enough. */
    static BufferedImage transform(BufferedImage src, double degrees, boolean flipH, boolean flipV) {
        return transform(src, degrees, flipH, flipV, 1);
    }

    /**
     * Stretches (height × stretch), rotates (clockwise, degrees) and mirrors an image; the
     * result is just big enough.
     */
    static BufferedImage transform(BufferedImage src, double degrees, boolean flipH, boolean flipV, double stretch) {
        double rad = Math.toRadians(degrees);
        double cos = Math.abs(Math.cos(rad)), sin = Math.abs(Math.sin(rad));
        int w = src.getWidth();
        double h = src.getHeight() * stretch;
        int nw = Math.max(1, (int) Math.ceil(w * cos + h * sin));
        int nh = Math.max(1, (int) Math.ceil(w * sin + h * cos));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(nw / 2.0, nh / 2.0);
        g.rotate(rad);
        g.scale(flipH ? -1 : 1, flipV ? -1 : 1);
        g.translate(-w / 2.0, -h / 2.0);
        g.scale(1, stretch);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /**
     * Text drawn as shapes: optionally bent into an arch (like college / team shirts) and
     * with an outline around the letters (like names on sports jerseys).
     */
    static BufferedImage renderShapedText(String text, int rgb, Font font, Integer outlineRgb, boolean arched) {
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = probe.createGraphics();
        pg.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        java.awt.font.FontRenderContext frc = pg.getFontRenderContext();
        java.awt.font.GlyphVector gv = font.createGlyphVector(frc, text);
        pg.dispose();
        java.awt.geom.GeneralPath all = new java.awt.geom.GeneralPath();
        double total = gv.getLogicalBounds().getWidth();
        double ascent = font.getLineMetrics(text, frc).getAscent();
        if (!arched || text.length() < 2) {
            all.append(gv.getOutline(), false);
        } else {
            // the middle of the text sits on top of a circle; letters are turned to follow it
            double radius = Math.max(total * 0.85, ascent * 2.2);
            for (int i = 0; i < gv.getNumGlyphs(); i++) {
                Shape glyph = gv.getGlyphOutline(i);
                java.awt.geom.Point2D pos = gv.getGlyphPosition(i);
                double adv = gv.getGlyphMetrics(i).getAdvance();
                double centre = pos.getX() + adv / 2;
                double angle = (centre - total / 2) / radius;
                java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
                at.translate(radius * Math.sin(angle), radius - radius * Math.cos(angle));
                at.rotate(angle);
                at.translate(-centre, 0);
                all.append(at.createTransformedShape(glyph), false);
            }
        }
        float stroke = outlineRgb == null ? 0 : font.getSize2D() * 0.14f;
        java.awt.geom.Rectangle2D b = all.getBounds2D();
        int pad = (int) Math.ceil(stroke / 2 + 6);
        BufferedImage image = new BufferedImage((int) Math.ceil(b.getWidth()) + pad * 2,
                (int) Math.ceil(b.getHeight()) + pad * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(pad - b.getX(), pad - b.getY());
        if (outlineRgb != null) {
            g.setColor(new Color(outlineRgb));
            g.setStroke(new java.awt.BasicStroke(stroke, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.draw(all);
            g.fill(all);
        }
        g.setColor(new Color(rgb));
        g.fill(all);
        g.dispose();
        return image;
    }

    /** The font of a text layer: its own font family (bundled or system), or the default block font. */
    public static Font fontFor(TextSticker t) {
        int style = (t.isBold() ? Font.BOLD : Font.PLAIN) | (t.isItalic() ? Font.ITALIC : 0);
        if (t.getFontName() == null) {
            return TEXT_FONT.deriveFont(style, TEXT_PX);
        }
        // the bundled calligraphy fonts have their own weight: no synthetic bold, it smears the strokes
        if (Fonts.isArabicScript(t.getFontName())) {
            style = t.isItalic() ? Font.ITALIC : Font.PLAIN;
        }
        return Fonts.font(t.getFontName(), style, TEXT_PX);
    }

    /** Keeps the transparency of every pixel and replaces its color with the ink. */
    static BufferedImage tint(BufferedImage source, int rgb) {
        BufferedImage out = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int alpha = (source.getRGB(x, y) >>> 24);
                out.setRGB(x, y, (alpha << 24) | (rgb & 0xFFFFFF));
            }
        }
        return out;
    }

    /**
     * Draws a text layer as shapes: one or more lines, aligned left / centre / right, with
     * an optional outline and an optional arch. Every line is laid out with a
     * {@link TextLayout}, which does the bidirectional ordering and the shaping that Urdu
     * and Arabic need (joined letters, Nastaliq stacking), so right-to-left text works.
     */
    static BufferedImage renderText(TextSticker t, int rgb) {
        Font font = fontFor(t);
        String[] lines = t.getLines();
        FontRenderContext frc = new FontRenderContext(null, true, true);
        TextLayout[] layouts = new TextLayout[lines.length];
        String[] shown = new String[lines.length];
        double[] baselines = new double[lines.length];
        double maxWidth = 0;
        double y = 0;
        TextLayout previous = null;
        int offset = 0; // position of the line in the whole text (for the styled parts)
        for (int i = 0; i < lines.length; i++) {
            shown[i] = t.isUpperCase() ? lines[i].toUpperCase() : lines[i];
            if (!shown[i].isEmpty()) {
                boolean styled = !t.isArched() && shown[i].length() == lines[i].length() && !t.getRuns().isEmpty();
                layouts[i] = styled ? new TextLayout(styledLine(t, shown[i], offset, font, rgb).getIterator(), frc)
                        : new TextLayout(shown[i], font, frc);
            }
            TextLayout probe = layouts[i] != null ? layouts[i] : new TextLayout("Hg", font, frc);
            // each line is as tall as its biggest word
            y = previous == null ? probe.getAscent()
                    : y + (previous.getDescent() + previous.getLeading() + probe.getAscent()) * t.getLineSpacing();
            baselines[i] = y;
            previous = probe;
            if (layouts[i] != null) {
                maxWidth = Math.max(maxWidth, layouts[i].getOutline(null).getBounds2D().getWidth());
            }
            offset += lines[i].length() + 1;
        }
        java.awt.geom.GeneralPath all = new java.awt.geom.GeneralPath();
        double[] xs = new double[lines.length];
        for (int i = 0; i < lines.length; i++) {
            TextLayout tl = layouts[i];
            if (tl == null) {
                continue;
            }
            if (t.isArched()) {
                double lineHeight = tl.getAscent() + tl.getDescent();
                Shape shape = archedLine(tl, font, frc, shown[i], Math.max(maxWidth * 0.85, lineHeight * 2.2)
                        + baselines[i] - baselines[0], maxWidth);
                all.append(AffineTransform.getTranslateInstance(0, baselines[i] - baselines[0]).createTransformedShape(shape), false);
            } else {
                // align by the visible ink (calligraphy fonts reach far past their advance)
                Rectangle2D vb = tl.getOutline(null).getBounds2D();
                xs[i] = switch (t.getAlign()) {
                    case TextSticker.ALIGN_LEFT -> -vb.getX();
                    case TextSticker.ALIGN_RIGHT -> maxWidth - vb.getWidth() - vb.getX();
                    default -> (maxWidth - vb.getWidth()) / 2 - vb.getX();
                };
                all.append(tl.getOutline(AffineTransform.getTranslateInstance(xs[i], baselines[i])), false);
            }
        }
        Integer outline = t.getOutlineRgb();
        float stroke = outline == null ? 0 : font.getSize2D() * 0.12f;
        Rectangle2D b = all.getBounds2D();
        if (b.isEmpty()) {
            b = new Rectangle2D.Double(0, 0, 1, font.getSize2D());
        }
        int pad = (int) Math.ceil(stroke / 2 + 8);
        BufferedImage image = new BufferedImage((int) Math.ceil(b.getWidth()) + pad * 2,
                (int) Math.ceil(b.getHeight()) + pad * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.translate(pad - b.getX(), pad - b.getY());
        if (outline != null) {
            g.setColor(new Color(outline));
            g.setStroke(new java.awt.BasicStroke(stroke, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.draw(all);
            g.fill(all);
        }
        g.setColor(new Color(rgb));
        if (t.isArched() || t.getRuns().isEmpty()) {
            g.fill(all);
        } else {
            // styled words carry their own colours: the layout draws every part in its colour
            for (int i = 0; i < lines.length; i++) {
                if (layouts[i] != null) {
                    layouts[i].draw(g, (float) xs[i], (float) baselines[i]);
                }
            }
        }
        g.dispose();
        return image;
    }

    /** One line with its styled parts: bigger / smaller words, own colours, bold. */
    private static java.text.AttributedString styledLine(TextSticker t, String line, int offset, Font font, int ink) {
        java.text.AttributedString as = new java.text.AttributedString(line);
        as.addAttribute(java.awt.font.TextAttribute.FONT, font);
        as.addAttribute(java.awt.font.TextAttribute.FOREGROUND, new Color(ink));
        for (com.clothcraft.model.TextRun r : t.getRuns()) {
            int from = Math.max(0, r.start() - offset);
            int to = Math.min(line.length(), r.end() - offset);
            if (from >= to) {
                continue;
            }
            Font f = font.deriveFont(r.bold() && !Fonts.isArabicScript(t.getFontName()) ? font.getStyle() | Font.BOLD : font.getStyle(),
                    (float) (font.getSize2D() * r.size()));
            as.addAttribute(java.awt.font.TextAttribute.FONT, f, from, to);
            if (r.rgb() != null) {
                as.addAttribute(java.awt.font.TextAttribute.FOREGROUND, new Color(r.rgb()), from, to);
            }
        }
        return as;
    }

    /**
     * One line bent into an arch (the middle on top). The glyphs come from a shaped,
     * bidi-ordered glyph vector, so Urdu / Arabic letters stay joined.
     */
    private static Shape archedLine(TextLayout tl, Font font, FontRenderContext frc, String line, double radius, double maxWidth) {
        char[] chars = line.toCharArray();
        int flags = java.text.Bidi.requiresBidi(chars, 0, chars.length) ? Font.LAYOUT_RIGHT_TO_LEFT : Font.LAYOUT_LEFT_TO_RIGHT;
        GlyphVector gv = font.layoutGlyphVector(frc, chars, 0, chars.length, flags);
        double total = gv.getLogicalBounds().getWidth();
        java.awt.geom.GeneralPath path = new java.awt.geom.GeneralPath();
        double ascent = tl.getAscent();
        for (int i = 0; i < gv.getNumGlyphs(); i++) {
            Shape glyph = gv.getGlyphOutline(i);
            java.awt.geom.Point2D pos = gv.getGlyphPosition(i);
            double adv = gv.getGlyphMetrics(i).getAdvance();
            double centre = pos.getX() + adv / 2;
            double angle = (centre - total / 2) / radius;
            AffineTransform at = new AffineTransform();
            at.translate(maxWidth / 2 + radius * Math.sin(angle), ascent + radius - radius * Math.cos(angle));
            at.rotate(angle);
            at.translate(-centre, 0);
            path.append(at.createTransformedShape(glyph), false);
        }
        return path;
    }

    /** A bold, condensed font if the system has one (Impact, Bebas, ...), otherwise SansSerif bold. */
    private static Font pickTextFont() {
        List<String> wanted = List.of("Impact", "Bebas Neue", "Oswald", "Arial Black", "Helvetica Neue");
        try {
            List<String> available = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String name : wanted) {
                if (available.contains(name)) {
                    return new Font(name, Font.BOLD, (int) TEXT_PX);
                }
            }
        } catch (Exception e) {
            // headless or unusual system: use the default below
        }
        return new Font("SansSerif", Font.BOLD, (int) TEXT_PX);
    }
}
