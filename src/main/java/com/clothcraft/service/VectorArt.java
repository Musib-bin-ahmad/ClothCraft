package com.clothcraft.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Vector art: coloured outlines in a box of {@code width × height} units. It can be drawn
 * at any size without getting blurry, and saved / read as a small SVG file (the standard
 * vector format that print shops and Illustrator / Inkscape open).
 */
public record VectorArt(double width, double height, List<Layer> layers) {

    /** One filled outline (holes by the even-odd rule) in one colour. */
    public record Layer(int rgb, Path2D path) {
    }

    /**
     * Draws the art into a picture {@code pixelWidth} pixels wide (height in proportion).
     *
     * @param ink null = the art's own colours, otherwise every layer in this one colour
     */
    public BufferedImage render(int pixelWidth, Integer ink) {
        int pw = Math.max(1, pixelWidth);
        int ph = Math.max(1, (int) Math.round(pw * height / Math.max(1e-9, width)));
        BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        double s = pw / Math.max(1e-9, width);
        g.scale(s, s);
        // a hair-thin outline of the own colour closes the tiny gaps between neighbouring colours
        g.setStroke(new java.awt.BasicStroke((float) (0.6 / s * Math.max(1, s / 2))));
        for (Layer l : layers) {
            g.setColor(new Color(ink == null ? l.rgb() : ink));
            g.fill(l.path());
            if (layers.size() > 1) {
                g.draw(l.path());
            }
        }
        g.dispose();
        return img;
    }

    // ------------------------------------------------------------------ SVG

    /** The art as an SVG document. */
    public String toSvg() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT,
                "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 %.2f %.2f\" width=\"%.0f\" height=\"%.0f\">%n",
                width, height, width, height));
        for (Layer l : layers) {
            sb.append(String.format(Locale.ROOT, "  <path fill=\"#%06X\" fill-rule=\"evenodd\" d=\"", l.rgb() & 0xFFFFFF));
            double[] c = new double[6];
            for (PathIterator it = l.path().getPathIterator(null); !it.isDone(); it.next()) {
                switch (it.currentSegment(c)) {
                    case PathIterator.SEG_MOVETO -> sb.append(String.format(Locale.ROOT, "M%.2f %.2f", c[0], c[1]));
                    case PathIterator.SEG_LINETO -> sb.append(String.format(Locale.ROOT, "L%.2f %.2f", c[0], c[1]));
                    case PathIterator.SEG_QUADTO -> sb.append(String.format(Locale.ROOT, "Q%.2f %.2f %.2f %.2f", c[0], c[1], c[2], c[3]));
                    case PathIterator.SEG_CUBICTO -> sb.append(String.format(Locale.ROOT, "C%.2f %.2f %.2f %.2f %.2f %.2f",
                            c[0], c[1], c[2], c[3], c[4], c[5]));
                    case PathIterator.SEG_CLOSE -> sb.append('Z');
                    default -> {
                    }
                }
            }
            sb.append("\"/>\n");
        }
        sb.append("</svg>\n");
        return sb.toString();
    }

    /**
     * Reads SVG files written by {@link #toSvg()} (and simple ones from other programs):
     * the viewBox and {@code <path fill d>} elements with absolute M, L, H, V, Q, C, Z commands.
     *
     * @throws IllegalArgumentException if the document is not understood
     */
    public static VectorArt fromSvg(String svg) {
        double[] box = numbers(attr(svg, svg.indexOf("<svg"), "viewBox"));
        if (box.length < 4) {
            throw new IllegalArgumentException("The SVG has no viewBox");
        }
        List<Layer> layers = new ArrayList<>();
        int at = 0;
        while ((at = svg.indexOf("<path", at)) >= 0) {
            String d = attr(svg, at, "d");
            String fill = attr(svg, at, "fill");
            int rgb = 0;
            if (fill != null && fill.startsWith("#") && fill.length() >= 7) {
                rgb = Integer.parseInt(fill.substring(1, 7), 16);
            }
            if (d != null) {
                layers.add(new Layer(rgb, parsePath(d)));
            }
            at += 5;
        }
        AffineTransform shift = AffineTransform.getTranslateInstance(-box[0], -box[1]);
        List<Layer> moved = new ArrayList<>();
        for (Layer l : layers) {
            Path2D p = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            p.append(l.path().getPathIterator(shift), false);
            moved.add(new Layer(l.rgb(), p));
        }
        return new VectorArt(box[2], box[3], moved);
    }

    private static String attr(String s, int from, String name) {
        int end = s.indexOf('>', from);
        if (from < 0 || end < 0) {
            return null;
        }
        String tag = s.substring(from, end);
        int i = tag.indexOf(" " + name + "=\"");
        if (i < 0) {
            return null;
        }
        int start = i + name.length() + 3;
        return tag.substring(start, tag.indexOf('"', start));
    }

    private static double[] numbers(String s) {
        if (s == null || s.isBlank()) {
            return new double[0];
        }
        String[] parts = s.trim().split("[\\s,]+");
        double[] out = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Double.parseDouble(parts[i]);
        }
        return out;
    }

    static Path2D parsePath(String d) {
        Path2D p = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("([MLHVQCZmlhvqcz])([^MLHVQCZmlhvqcz]*)").matcher(d);
        double cx = 0, cy = 0;
        while (m.find()) {
            char cmd = m.group(1).charAt(0);
            double[] n = numbers(m.group(2).replace("-", " -").replaceAll("e -", "e-"));
            switch (cmd) {
                case 'M' -> {
                    p.moveTo(n[0], n[1]);
                    cx = n[0];
                    cy = n[1];
                    for (int i = 2; i + 1 < n.length; i += 2) {
                        p.lineTo(n[i], n[i + 1]);
                        cx = n[i];
                        cy = n[i + 1];
                    }
                }
                case 'L' -> {
                    for (int i = 0; i + 1 < n.length; i += 2) {
                        p.lineTo(n[i], n[i + 1]);
                        cx = n[i];
                        cy = n[i + 1];
                    }
                }
                case 'H' -> {
                    cx = n[0];
                    p.lineTo(cx, cy);
                }
                case 'V' -> {
                    cy = n[0];
                    p.lineTo(cx, cy);
                }
                case 'Q' -> {
                    for (int i = 0; i + 3 < n.length; i += 4) {
                        p.quadTo(n[i], n[i + 1], n[i + 2], n[i + 3]);
                        cx = n[i + 2];
                        cy = n[i + 3];
                    }
                }
                case 'C' -> {
                    for (int i = 0; i + 5 < n.length; i += 6) {
                        p.curveTo(n[i], n[i + 1], n[i + 2], n[i + 3], n[i + 4], n[i + 5]);
                        cx = n[i + 4];
                        cy = n[i + 5];
                    }
                }
                case 'Z', 'z' -> p.closePath();
                default -> throw new IllegalArgumentException("Unsupported SVG path command: " + cmd
                        + " (only absolute commands are read)");
            }
        }
        return p;
    }
}
