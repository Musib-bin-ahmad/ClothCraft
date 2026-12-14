package com.clothcraft.ui;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/** The right-hand sidebar: four tabs (Add, Layers, Shirt, Studio) and the price card at the bottom. */
public class SidebarPanel extends JPanel {

    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final JToggleButton[] tabs = new JToggleButton[4];

    public SidebarPanel(JPanel add, JPanel layers, JPanel shirt, JPanel studio, PriceCard price, com.clothcraft.model.DesignModel model) {
        super(new BorderLayout());
        setBackground(Theme.LIGHT_BG);
        setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER));
        setPreferredSize(new Dimension(340, 600));

        JPanel tabBar = new JPanel(new GridLayout(1, 4, 3, 0)) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.DARK_PANEL);
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 14, 14));
                g.dispose();
            }
        };
        tabBar.setOpaque(false);
        tabBar.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        String[] names = {"Add", "Layers", "Shirt", "Studio"};
        JPanel[] contents = {add, layers, shirt, studio};
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < names.length; i++) {
            String name = names[i];
            JToggleButton tab = new JToggleButton(name, i == 0) {
                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (isSelected()) {
                        g.setColor(Theme.CARD_HOVER);
                        g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight() - 1, 10, 10));
                        g.setPaint(Theme.accentPaint(getWidth() * 0.25f, getWidth() * 0.75f));
                        g.fill(new RoundRectangle2D.Double(getWidth() * 0.25, getHeight() - 4, getWidth() * 0.5, 2.5, 3, 3));
                    }
                    g.dispose();
                    setForeground(isSelected() ? Theme.TEXT : Theme.MUTED);
                    super.paintComponent(g0);
                }
            };
            tab.setFont(Theme.BOLD);
            tab.setContentAreaFilled(false);
            tab.setBorderPainted(false);
            tab.setFocusPainted(false);
            tab.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            tab.setPreferredSize(new Dimension(70, 34));
            tab.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
            tab.addActionListener(e -> cards.show(pages, name));
            tab.setActionCommand(name);
            group.add(tab);
            tabBar.add(tab);
            tabs[i] = tab;

            JPanel holder = new WidthTrackingPanel();
            holder.setBackground(Theme.LIGHT_BG);
            holder.add(contents[i], BorderLayout.NORTH);
            JScrollPane scroll = new JScrollPane(holder);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.getVerticalScrollBar().setUnitIncrement(16);
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            pages.add(scroll, name);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Theme.LIGHT_BG);
        top.setBorder(BorderFactory.createEmptyBorder(12, 14, 4, 14));
        top.add(tabBar, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(pages, BorderLayout.CENTER);
        add(price, BorderLayout.SOUTH);

        // the Layers tab shows how many prints there are
        model.addListener(design -> tabs[1].setText(design.getStickers().isEmpty()
                ? "Layers" : "Layers " + design.getStickers().size()));
    }

    public void showTab(int index) {
        tabs[index].setSelected(true);
        cards.show(pages, tabs[index].getActionCommand());
    }

    /** A panel that always takes the width of the scroll pane, so nothing is cut off on the right. */
    private static class WidthTrackingPanel extends JPanel implements javax.swing.Scrollable {
        WidthTrackingPanel() {
            super(new BorderLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return visible.height - 32;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
