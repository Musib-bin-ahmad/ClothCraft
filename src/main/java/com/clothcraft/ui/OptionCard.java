package com.clothcraft.ui;

import com.clothcraft.model.CollarType;
import com.clothcraft.model.SleeveType;

import javax.swing.JToggleButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * A large selectable card with a small drawing of the option (sleeve length or
 * collar style) and its name. Used instead of a plain list so the choice is visual.
 */
public class OptionCard extends JToggleButton {

    private final Object option;
    private boolean hover;

    public OptionCard(String label, Object option) {
        super(label);
        this.option = option;
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(80, 78));
        setFont(Theme.SMALL);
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

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        boolean on = isSelected();
        RoundRectangle2D card = new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, 14, 14);
        g.setColor(on ? Theme.ACCENT_LIGHT : hover ? Theme.CARD_HOVER : Theme.CARD);
        g.fill(card);
        if (on) {
            g.setPaint(Theme.accentPaint(0, getWidth()));
        } else {
            g.setColor(hover ? Theme.BORDER_STRONG : Theme.BORDER);
        }
        g.setStroke(new BasicStroke(on ? 2f : 1f));
        g.draw(card);

        // the little drawing
        g.translate(getWidth() / 2.0 - 20, 10);
        g.setColor(on ? Theme.ACCENT_TEXT : Theme.MUTED);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (option instanceof SleeveType s) {
            g.draw(shirtIcon(s));
        } else if (option instanceof CollarType c) {
            drawCollar(g, c);
        }
        g.translate(-(getWidth() / 2.0 - 20), -10);

        g.setFont(getFont());
        g.setColor(on ? Color.WHITE : Theme.DARK_TEXT);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2, getHeight() - 11);
        g.dispose();
    }

    /** A 40 x 40 shirt outline with the given sleeves. */
    private static Path2D shirtIcon(SleeveType type) {
        Path2D p = new Path2D.Double();
        p.moveTo(15, 3);
        p.quadTo(20, 8, 25, 3);
        switch (type) {
            case SHORT -> {
                p.lineTo(33, 6);
                p.lineTo(39, 15);
                p.lineTo(33, 19);
                p.lineTo(31, 16);
            }
            case LONG -> {
                p.lineTo(33, 6);
                p.lineTo(38, 36);
                p.lineTo(34, 37);
                p.lineTo(31, 17);
            }
            default -> {
                p.lineTo(30, 5);
                p.quadTo(29, 13, 31, 16);
            }
        }
        p.lineTo(31, 38);
        p.lineTo(9, 38);
        p.lineTo(9, 16);
        switch (type) {
            case SHORT -> {
                p.lineTo(7, 19);
                p.lineTo(1, 15);
                p.lineTo(7, 6);
            }
            case LONG -> {
                p.lineTo(6, 37);
                p.lineTo(2, 36);
                p.lineTo(7, 6);
            }
            default -> {
                p.quadTo(11, 13, 10, 5);
            }
        }
        p.closePath();
        return p;
    }

    private static void drawCollar(Graphics2D g, CollarType c) {
        Path2D shoulders = new Path2D.Double();
        shoulders.moveTo(2, 14);
        shoulders.lineTo(12, 8);
        shoulders.moveTo(28, 8);
        shoulders.lineTo(38, 14);
        g.draw(shoulders);
        Path2D neck = new Path2D.Double();
        switch (c) {
            case ROUND -> {
                neck.moveTo(12, 8);
                neck.quadTo(20, 24, 28, 8);
                neck.moveTo(12, 8);
                neck.quadTo(20, 18, 28, 8);
            }
            case V_NECK -> {
                neck.moveTo(12, 8);
                neck.lineTo(20, 28);
                neck.lineTo(28, 8);
            }
            case POLO -> {
                neck.moveTo(12, 8);
                neck.lineTo(19, 17);
                neck.lineTo(14, 22);
                neck.lineTo(9, 12);
                neck.moveTo(28, 8);
                neck.lineTo(21, 17);
                neck.lineTo(26, 22);
                neck.lineTo(31, 12);
                neck.moveTo(20, 17);
                neck.lineTo(20, 32);
            }
            default -> {
                neck.moveTo(12, 8);
                neck.quadTo(20, 16, 28, 8);
            }
        }
        g.draw(neck);
    }
}
