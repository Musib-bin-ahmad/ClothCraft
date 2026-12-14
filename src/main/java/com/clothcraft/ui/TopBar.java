package com.clothcraft.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** The header: logo, design name, undo / redo, open / save and the cart button with a counter. */
public class TopBar extends JPanel {

    final FlatButton undo = icon(Icons.Kind.UNDO, "Undo (Ctrl+Z)");
    final FlatButton redo = icon(Icons.Kind.REDO, "Redo (Ctrl+Y)");
    final FlatButton open = new FlatButton("Open", Icons.of(Icons.Kind.OPEN, 16, Theme.TEXT), FlatButton.Style.GHOST);
    final FlatButton save = new FlatButton("Save", Icons.of(Icons.Kind.SAVE, 16, Theme.TEXT), FlatButton.Style.GHOST);
    final FlatButton cart = new FlatButton("Cart", Icons.of(Icons.Kind.CART, 16, Color.WHITE), FlatButton.Style.ACCENT);
    private final JLabel designName = new JLabel();

    public TopBar() {
        super(new BorderLayout());
        setBackground(Theme.BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(8, 16, 8, 16)));

        JPanel logo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        logo.setOpaque(false);
        logo.add(new LogoMark());
        JLabel name = new JLabel("<html><span style='color:#ECEEF3'>Cloth</span><span style='color:#C084FC'>Craft</span></html>");
        name.setFont(Theme.LOGO);
        logo.add(name);
        logo.add(Box.createHorizontalStrut(18));
        designName.setFont(Theme.BASE);
        designName.setForeground(Theme.MUTED);
        logo.add(designName);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        actions.add(undo);
        actions.add(redo);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(open);
        actions.add(save);
        actions.add(Box.createHorizontalStrut(4));
        actions.add(cart);

        add(logo, BorderLayout.WEST);
        add(actions, BorderLayout.EAST);
        open.setToolTipText("Open a saved design (Ctrl+O)");
        save.setToolTipText("Save this design (Ctrl+S)");
        cart.setToolTipText("Show the cart");
    }

    private static FlatButton icon(Icons.Kind kind, String tip) {
        FlatButton b = new FlatButton(null, Icons.of(kind, 18, Theme.TEXT), FlatButton.Style.ICON);
        b.setToolTipText(tip);
        return b;
    }

    public void setDesignName(String text) {
        designName.setText(text);
    }

    public void setCartCount(int count) {
        cart.setText(count == 0 ? "Cart" : "Cart · " + count);
    }

    /** A small shirt inside a dashed square. */
    private static class LogoMark extends JPanel {
        LogoMark() {
            setOpaque(false);
            setPreferredSize(new Dimension(34, 34));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(Theme.accentPaint(2, 31));
            g.fill(new RoundRectangle2D.Double(2, 2, 29, 29, 9, 9));
            Path2D shirt = new Path2D.Double();
            shirt.moveTo(12, 9);
            shirt.quadTo(16.5, 12, 21, 9);
            shirt.lineTo(26, 12);
            shirt.lineTo(24, 16);
            shirt.lineTo(22, 15);
            shirt.lineTo(22, 25);
            shirt.lineTo(11, 25);
            shirt.lineTo(11, 15);
            shirt.lineTo(9, 16);
            shirt.lineTo(7, 12);
            shirt.closePath();
            g.setColor(Color.WHITE);
            g.fill(shirt);
            g.dispose();
        }
    }
}
