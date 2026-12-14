package com.clothcraft.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/** Small line icons drawn with Graphics2D, so the project needs no icon files. */
public final class Icons {

    public enum Kind { UNDO, REDO, CART, IMAGE, TEXT, UP, DOWN, TRASH, OPEN, SAVE, RULER, SPARKLE, ROTATE_LEFT, ROTATE_RIGHT, MIRROR, FLIP_V, CENTRE, FIT, SHIRT, PHOTO }

    private Icons() {
    }

    public static Icon of(Kind kind, int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.translate(x, y);
                g.scale(size / 20.0, size / 20.0);
                g.setColor(color);
                g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                draw(g, kind);
                g.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    /** Four-pointed sparkle star centred on (cx, cy). */
    private static Path2D star(double cx, double cy, double r, double w) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.quadTo(cx + w * 0.4, cy - w * 0.4, cx + r, cy);
        p.quadTo(cx + w * 0.4, cy + w * 0.4, cx, cy + r);
        p.quadTo(cx - w * 0.4, cy + w * 0.4, cx - r, cy);
        p.quadTo(cx - w * 0.4, cy - w * 0.4, cx, cy - r);
        p.closePath();
        return p;
    }

    /** The sparkle used for AI and ideas actions (an emoji glyph is missing in many fonts). */
    public static Icon sparkle(int size, Color color) {
        return of(Kind.SPARKLE, size, color);
    }

    private static void draw(Graphics2D g, Kind kind) {
        switch (kind) {
            case UNDO, REDO -> {
                if (kind == Kind.REDO) {
                    g.scale(-1, 1);
                    g.translate(-20, 0);
                }
                g.draw(new Arc2D.Double(4, 5, 13, 11, 90, -200, Arc2D.OPEN));
                Path2D head = new Path2D.Double();
                head.moveTo(8, 2.5);
                head.lineTo(4.5, 5.5);
                head.lineTo(8, 8.5);
                g.draw(head);
            }
            case CART -> {
                Path2D p = new Path2D.Double();
                p.moveTo(2, 3);
                p.lineTo(5, 3);
                p.lineTo(7, 13);
                p.lineTo(16, 13);
                p.lineTo(18, 6);
                p.lineTo(6, 6);
                g.draw(p);
                g.fill(new Ellipse2D.Double(7, 15, 2.6, 2.6));
                g.fill(new Ellipse2D.Double(14, 15, 2.6, 2.6));
            }
            case IMAGE -> {
                g.draw(new RoundRectangle2D.Double(2.5, 3.5, 15, 13, 3, 3));
                g.draw(new Ellipse2D.Double(6, 6.5, 3, 3));
                Path2D m = new Path2D.Double();
                m.moveTo(3, 15);
                m.lineTo(8, 10.5);
                m.lineTo(11, 13);
                m.lineTo(13.5, 11);
                m.lineTo(17, 14);
                g.draw(m);
            }
            case TEXT -> {
                g.draw(new Line2D.Double(4, 4, 16, 4));
                g.draw(new Line2D.Double(10, 4, 10, 17));
                g.draw(new Line2D.Double(7.5, 17, 12.5, 17));
            }
            case UP, DOWN -> {
                if (kind == Kind.DOWN) {
                    g.rotate(Math.PI, 10, 10);
                }
                g.draw(new Line2D.Double(10, 16, 10, 4));
                Path2D a = new Path2D.Double();
                a.moveTo(5, 9);
                a.lineTo(10, 4);
                a.lineTo(15, 9);
                g.draw(a);
            }
            case TRASH -> {
                g.draw(new Line2D.Double(3.5, 5.5, 16.5, 5.5));
                g.draw(new Rectangle2D.Double(8, 2.5, 4, 3));
                Path2D b = new Path2D.Double();
                b.moveTo(5, 5.5);
                b.lineTo(6, 17);
                b.lineTo(14, 17);
                b.lineTo(15, 5.5);
                g.draw(b);
                g.draw(new Line2D.Double(8.5, 8.5, 8.8, 14));
                g.draw(new Line2D.Double(11.5, 8.5, 11.2, 14));
            }
            case OPEN -> {
                Path2D f = new Path2D.Double();
                f.moveTo(2.5, 16);
                f.lineTo(2.5, 4);
                f.lineTo(7.5, 4);
                f.lineTo(9.5, 6);
                f.lineTo(16, 6);
                f.lineTo(16, 8.5);
                g.draw(f);
                Path2D t = new Path2D.Double();
                t.moveTo(2.5, 16);
                t.lineTo(5, 8.5);
                t.lineTo(18.5, 8.5);
                t.lineTo(16, 16);
                t.closePath();
                g.draw(t);
            }
            case SAVE -> {
                g.draw(new Line2D.Double(10, 3, 10, 13));
                Path2D a = new Path2D.Double();
                a.moveTo(6, 9);
                a.lineTo(10, 13);
                a.lineTo(14, 9);
                g.draw(a);
                g.draw(new Line2D.Double(3.5, 17, 16.5, 17));
            }
            case RULER -> {
                g.draw(new RoundRectangle2D.Double(2, 6.5, 16, 7, 2, 2));
                for (int i = 0; i < 4; i++) {
                    g.draw(new Line2D.Double(5 + i * 3.3, 6.5, 5 + i * 3.3, i % 2 == 0 ? 10 : 9));
                }
            }
            case ROTATE_LEFT, ROTATE_RIGHT -> {
                if (kind == Kind.ROTATE_LEFT) {
                    g.scale(-1, 1);
                    g.translate(-20, 0);
                }
                g.draw(new Arc2D.Double(3.5, 3.5, 13, 13, 120, -280, Arc2D.OPEN));
                Path2D head = new Path2D.Double();
                head.moveTo(12.5, 1.2);
                head.lineTo(16.6, 4.3);
                head.lineTo(12.2, 6.8);
                g.draw(head);
            }
            case MIRROR, FLIP_V -> {
                if (kind == Kind.FLIP_V) {
                    g.rotate(Math.PI / 2, 10, 10);
                }
                g.draw(new Line2D.Double(10, 2, 10, 18));
                Path2D l = new Path2D.Double();
                l.moveTo(7.5, 5);
                l.lineTo(2.5, 15);
                l.lineTo(7.5, 15);
                l.closePath();
                g.fill(l);
                Path2D r = new Path2D.Double();
                r.moveTo(12.5, 5);
                r.lineTo(17.5, 15);
                r.lineTo(12.5, 15);
                r.closePath();
                g.draw(r);
            }
            case CENTRE -> {
                g.draw(new RoundRectangle2D.Double(2.5, 2.5, 15, 15, 3, 3));
                g.fill(new RoundRectangle2D.Double(6.5, 7, 7, 6, 1.5, 1.5));
                g.draw(new Line2D.Double(10, 2.5, 10, 5.5));
                g.draw(new Line2D.Double(10, 14.5, 10, 17.5));
            }
            case FIT -> {
                g.draw(new RoundRectangle2D.Double(2.5, 2.5, 15, 15, 3, 3));
                g.draw(new Line2D.Double(6, 6, 14, 14));
                g.draw(new Line2D.Double(6, 6, 6, 9.5));
                g.draw(new Line2D.Double(6, 6, 9.5, 6));
                g.draw(new Line2D.Double(14, 14, 14, 10.5));
                g.draw(new Line2D.Double(14, 14, 10.5, 14));
            }
            case SHIRT -> {
                Path2D p = new Path2D.Double();
                p.moveTo(7, 2.5);
                p.lineTo(2, 5.5);
                p.lineTo(3.8, 9.5);
                p.lineTo(5.5, 8.6);
                p.lineTo(5.5, 17.5);
                p.lineTo(14.5, 17.5);
                p.lineTo(14.5, 8.6);
                p.lineTo(16.2, 9.5);
                p.lineTo(18, 5.5);
                p.lineTo(13, 2.5);
                p.quadTo(10, 5.5, 7, 2.5);
                p.closePath();
                g.draw(p);
            }
            case PHOTO -> {
                g.draw(new RoundRectangle2D.Double(2, 5, 16, 12, 3, 3));
                g.draw(new Ellipse2D.Double(6.5, 7.5, 7, 7));
                g.draw(new Line2D.Double(7, 5, 8.5, 2.8));
                g.draw(new Line2D.Double(8.5, 2.8, 11.5, 2.8));
                g.draw(new Line2D.Double(11.5, 2.8, 13, 5));
            }
            case SPARKLE -> {
                g.fill(star(8.5, 10.5, 7.5, 2.2));
                g.fill(star(16, 4, 3.6, 1.1));
                g.fill(star(15.5, 16, 2.8, 0.9));
            }
            default -> {
            }
        }
    }
}
