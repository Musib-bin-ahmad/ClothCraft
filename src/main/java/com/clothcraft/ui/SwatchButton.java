package com.clothcraft.ui;

import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/** A round color swatch. The "custom" swatch shows a rainbow and opens a color chooser. */
public class SwatchButton extends JButton {

    private Color color;   // null = custom / rainbow
    private boolean selected;

    public SwatchButton(Color color, String tooltip) {
        this.color = color;
        setToolTipText(tooltip);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(28, 28));
    }

    /** Changes the colour shown (used by the "same as body" swatch). */
    public void setColor(Color color) {
        this.color = color;
        repaint();
    }

    public Color getColor() {
        return color;
    }

    public void setSelectedSwatch(boolean selected) {
        this.selected = selected;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double d = Math.min(getWidth(), getHeight()) - 6;
        double x = (getWidth() - d) / 2;
        double y = (getHeight() - d) / 2;
        Ellipse2D circle = new Ellipse2D.Double(x, y, d, d);
        if (color == null) {
            g.setPaint(new LinearGradientPaint(new Point2D.Double(x, y), new Point2D.Double(x + d, y + d),
                    new float[]{0f, 0.25f, 0.5f, 0.75f, 1f},
                    new Color[]{Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.MAGENTA}));
        } else {
            g.setColor(color);
        }
        g.fill(circle);
        g.setColor(new Color(255, 255, 255, 70)); // a light ring, so dark colours stay visible
        g.draw(circle);
        if (selected) {
            g.setColor(Theme.ACCENT);
            g.setStroke(new java.awt.BasicStroke(2f));
            g.draw(new Ellipse2D.Double(x - 2.5, y - 2.5, d + 5, d + 5));
        }
        g.dispose();
    }
}
