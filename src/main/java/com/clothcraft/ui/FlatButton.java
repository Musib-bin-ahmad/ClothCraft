package com.clothcraft.ui;

import javax.swing.Icon;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** A flat, rounded button in one of a few styles. */
public class FlatButton extends JButton {

    public enum Style {
        /** filled green, white text: the main action */
        ACCENT,
        /** white with a grey outline */
        GHOST,
        /** transparent, only an icon; grey background on hover */
        ICON,
        /** for the dark panels and the preview toolbar */
        DARK,
        /** looks like a link */
        LINK
    }

    private final Style style;
    private boolean hover;
    private boolean active;

    public FlatButton(String text, Icon icon, Style style) {
        super(text, icon);
        this.style = style;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFont(style == Style.LINK ? Theme.SMALL : Theme.BOLD);
        setIconTextGap(6);
        switch (style) {
            case ACCENT -> {
                setForeground(Color.WHITE);
                setMargin(new Insets(10, 18, 10, 18));
            }
            case GHOST -> {
                setForeground(Theme.TEXT);
                setMargin(new Insets(7, 12, 7, 12));
            }
            case ICON -> setMargin(new Insets(6, 6, 6, 6));
            case DARK -> {
                setForeground(new Color(0xE6E8EE));
                setFont(Theme.BASE.deriveFont(12f));
                setMargin(new Insets(5, 10, 5, 10));
            }
            case LINK -> {
                setForeground(Theme.ACCENT_TEXT);
                setMargin(new Insets(2, 2, 2, 2));
            }
            default -> {
            }
        }
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }
        });
    }

    public FlatButton(String text, Style style) {
        this(text, null, style);
    }

    /** Highlights the button (used for the Front / Back toggle in the preview). */
    public void setActive(boolean active) {
        this.active = active;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 10, 10);
        boolean enabled = isEnabled();
        switch (style) {
            case ACCENT -> {
                if (!enabled) {
                    g.setColor(Theme.CARD_HOVER);
                } else {
                    if (hover) {
                        // soft glow around the button
                        for (int i = 3; i >= 1; i--) {
                            g.setColor(new Color(139, 92, 246, 22));
                            g.fill(new RoundRectangle2D.Double(0.5 - i, 0.5 - i, getWidth() - 1 + 2 * i, getHeight() - 1 + 2 * i, 12 + i, 12 + i));
                        }
                    }
                    g.setPaint(hover ? Theme.accentPaintHover(0, getWidth()) : Theme.accentPaint(0, getWidth()));
                }
                g.fill(shape);
                // a thin light line on top gives the button some depth
                g.setColor(new Color(255, 255, 255, 40));
                g.draw(new java.awt.geom.Line2D.Double(6, 1.5, getWidth() - 6, 1.5));
            }
            case GHOST -> {
                g.setColor(hover && enabled ? Theme.CARD_HOVER : Theme.CARD);
                g.fill(shape);
                g.setColor(hover && enabled ? Theme.BORDER_STRONG : Theme.BORDER);
                g.draw(shape);
            }
            case ICON -> {
                if (hover && enabled) {
                    g.setColor(Theme.CARD_HOVER);
                    g.fill(shape);
                }
            }
            case DARK -> {
                if (active) {
                    g.setPaint(Theme.accentPaint(0, getWidth()));
                    g.fill(shape);
                } else if (hover && enabled) {
                    g.setColor(new Color(255, 255, 255, 30));
                    g.fill(shape);
                }
            }
            default -> {
            }
        }
        g.dispose();
        super.paintComponent(g0);
    }
}
