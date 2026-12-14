package com.clothcraft.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.GraphicsEnvironment;
import java.awt.Paint;
import java.util.Arrays;
import java.util.List;

/**
 * Colours and fonts of the application: a dark "night studio" look with a
 * violet-to-pink accent gradient. All panels take their colours from here, so the
 * whole look can be changed in this one class.
 */
public final class Theme {

    // ---- accent (buttons, selection, highlights) ----
    public static final Color ACCENT = new Color(0x8B5CF6);        // violet
    public static final Color ACCENT_2 = new Color(0xEC4899);      // pink (end of the gradient)
    public static final Color ACCENT_DARK = new Color(0x7C4DEB);
    public static final Color ACCENT_TEXT = new Color(0xC4B5FD);   // accent coloured text on dark
    /** Background of selected items (a dark violet tint). */
    public static final Color ACCENT_LIGHT = new Color(0x2B2346);

    // ---- surfaces, from darkest to lightest ----
    public static final Color DARK_BG = new Color(0x0B0D11);       // editor cutting mat
    public static final Color BG = new Color(0x0F1116);            // window background
    public static final Color LIGHT_BG = new Color(0x14171D);      // sidebar ("surface")
    public static final Color DARK_PANEL = new Color(0x1A1E25);    // tab bars, ruler, chips
    public static final Color CARD = new Color(0x1D2129);          // cards, inputs, buttons
    public static final Color CARD_HOVER = new Color(0x262B35);
    public static final Color BORDER = new Color(0x2A303B);
    public static final Color BORDER_STRONG = new Color(0x3A4250);

    // ---- text ----
    public static final Color TEXT = new Color(0xECEEF3);
    public static final Color MUTED = new Color(0x8C94A4);
    public static final Color DARK_TEXT = new Color(0xD5D9E1);
    public static final Color DARK_MUTED = new Color(0x6E7686);

    // ---- 3D studio ----
    public static final Color STUDIO_TOP = new Color(0x2A2E37);
    public static final Color STUDIO_BOTTOM = new Color(0x0E1014);

    // ---- fonts ----
    private static final String FAMILY = pickFamily();
    public static final Font BASE = new Font(FAMILY, Font.PLAIN, 13);
    public static final Font SMALL = BASE.deriveFont(11.5f);
    public static final Font BOLD = BASE.deriveFont(Font.BOLD);
    public static final Font SECTION = BASE.deriveFont(Font.BOLD, 13.5f);
    public static final Font CAPS = BASE.deriveFont(Font.BOLD, 10.5f);
    public static final Font PRICE = BASE.deriveFont(Font.BOLD, 30f);
    public static final Font LOGO = BASE.deriveFont(Font.BOLD, 22f);

    private Theme() {
    }

    /** A modern UI font if the system has one, otherwise the Java default. */
    private static String pickFamily() {
        try {
            List<String> installed = Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
            for (String f : List.of("Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Ubuntu", "Noto Sans")) {
                if (installed.contains(f)) {
                    return f;
                }
            }
        } catch (Exception e) {
            // headless or unusual system
        }
        return "SansSerif";
    }

    /** The accent gradient, from violet (left) to pink (right). */
    public static Paint accentPaint(float x0, float x1) {
        return new GradientPaint(x0, 0, ACCENT, x1, 0, ACCENT_2);
    }

    /** A lighter version of the accent gradient for hover. */
    public static Paint accentPaintHover(float x0, float x1) {
        return new GradientPaint(x0, 0, ACCENT.brighter(), x1, 0, new Color(0xF472B6));
    }

    /** Nimbus look and feel in dark colours, so dialogs, menus and lists match. */
    public static void install() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.put("control", LIGHT_BG);
                    UIManager.put("info", CARD);
                    UIManager.put("nimbusBase", new Color(0x23262E));
                    UIManager.put("nimbusBlueGrey", new Color(0x3A404C));
                    UIManager.put("nimbusLightBackground", CARD);
                    UIManager.put("nimbusFocus", ACCENT);
                    UIManager.put("nimbusSelectionBackground", ACCENT);
                    UIManager.put("nimbusSelection", ACCENT);
                    UIManager.put("nimbusSelectedText", Color.WHITE);
                    UIManager.put("nimbusDisabledText", DARK_MUTED);
                    UIManager.put("nimbusOrange", ACCENT_2);
                    UIManager.put("text", TEXT);
                    UIManager.put("textForeground", TEXT);
                    UIManager.put("menuText", TEXT);
                    UIManager.put("infoText", TEXT);
                    UIManager.put("controlText", TEXT);
                    UIManager.put("defaultFont", BASE);
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception e) {
            // keep the default look and feel
        }
        UIManager.put("Table.alternateRowColor", new Color(0x191C23));
        UIManager.put("Table.background", CARD);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("ToolTip.background", new Color(0x2B2F3A));
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER_STRONG));
        UIManager.put("OptionPane.background", LIGHT_BG);
        UIManager.put("Panel.background", LIGHT_BG);
        UIManager.put("OptionPane.messageForeground", TEXT);
    }

    /** Gives a JComboBox the dark rounded look (Nimbus would draw it light). */
    @SuppressWarnings("unchecked")
    public static void styleCombo(javax.swing.JComboBox<?> box) {
        box.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            protected javax.swing.JButton createArrowButton() {
                javax.swing.JButton b = new javax.swing.JButton() {
                    @Override
                    protected void paintComponent(java.awt.Graphics g0) {
                        java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
                        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setColor(ACCENT_TEXT);
                        g.setStroke(new java.awt.BasicStroke(1.6f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
                        int cx = getWidth() / 2, cy = getHeight() / 2;
                        g.drawPolyline(new int[]{cx - 4, cx, cx + 4}, new int[]{cy - 2, cy + 2, cy - 2}, 3);
                        g.dispose();
                    }
                };
                b.setBorder(BorderFactory.createEmptyBorder());
                b.setPreferredSize(new java.awt.Dimension(26, 26));
                b.setContentAreaFilled(false);
                b.setFocusPainted(false);
                return b;
            }

            @Override
            public void paintCurrentValueBackground(java.awt.Graphics g, java.awt.Rectangle bounds, boolean hasFocus) {
                g.setColor(CARD);
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        box.setBackground(CARD);
        box.setForeground(TEXT);
        box.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER_STRONG),
                BorderFactory.createEmptyBorder(3, 6, 3, 2)));
        box.setFont(BASE);
        javax.swing.ListCellRenderer<? super Object> old = (javax.swing.ListCellRenderer<? super Object>) box.getRenderer();
        javax.swing.JComboBox<Object> any = (javax.swing.JComboBox<Object>) box;
        any.setRenderer((list, value, index, selected, focus) -> {
            java.awt.Component c = old.getListCellRendererComponent(list, value, index, selected, focus);
            if (c instanceof javax.swing.JComponent jc) {
                jc.setOpaque(true);
                jc.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
            }
            c.setBackground(selected && index >= 0 ? ACCENT_LIGHT : CARD);
            c.setForeground(TEXT);
            return c;
        });
    }

    /** A section caption, e.g. "Layers". */
    public static JLabel caption(String text) {
        JLabel label = new JLabel(text);
        label.setFont(SECTION);
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel muted(String text) {
        JLabel label = new JLabel(text);
        label.setFont(SMALL);
        label.setForeground(MUTED);
        return label;
    }

    public static Border sectionBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    /** Black or white, whichever is easier to read on the given background. */
    public static int contrastInk(int backgroundRgb) {
        Color c = new Color(backgroundRgb);
        double luminance = (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255;
        return luminance > 0.6 ? 0x1E1E1E : 0xFFFFFF;
    }
}
