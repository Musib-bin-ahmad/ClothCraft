package com.clothcraft.ui;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** A short message that slides up at the bottom of the window and fades away. */
public final class Toast extends JComponent {

    private final String text;
    private float alpha = 0f;
    private int offset = 16;
    private int age;

    private Toast(String text) {
        this.text = text;
    }

    /** Shows the message in the window that contains {@code anyComponent}. */
    public static void show(Component anyComponent, String text) {
        JRootPane root = SwingUtilities.getRootPane(anyComponent);
        if (root == null) {
            return;
        }
        JLayeredPane layers = root.getLayeredPane();
        for (Component c : layers.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if (c instanceof Toast) {
                layers.remove(c);
            }
        }
        Toast toast = new Toast(text);
        FontMetrics fm = toast.getFontMetrics(Theme.BOLD);
        int w = fm.stringWidth(text) + 56;
        int h = 40;
        toast.setBounds((layers.getWidth() - w) / 2, layers.getHeight() - h - 28, w, h);
        layers.add(toast, JLayeredPane.POPUP_LAYER);
        Timer timer = new Timer(16, null);
        timer.addActionListener(e -> {
            toast.age += 16;
            if (toast.age < 200) {
                toast.alpha = toast.age / 200f;
                toast.offset = (int) (16 * (1 - toast.alpha));
            } else if (toast.age > 2200) {
                toast.alpha = Math.max(0, 1 - (toast.age - 2200) / 300f);
            }
            if (toast.age > 2500) {
                timer.stop();
                layers.remove(toast);
                layers.repaint();
                return;
            }
            toast.repaint();
        });
        timer.start();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.translate(0, offset);
        g.setColor(new Color(0x262B35));
        g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight() - 2, getHeight(), getHeight()));
        g.setColor(Theme.BORDER_STRONG);
        g.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 3, getHeight(), getHeight()));
        g.setPaint(Theme.accentPaint(16, 25));
        g.fill(new Ellipse2D.Double(16, getHeight() / 2.0 - 5, 9, 9));
        g.setFont(Theme.BOLD);
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, 34, (getHeight() - 2 + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }
}
