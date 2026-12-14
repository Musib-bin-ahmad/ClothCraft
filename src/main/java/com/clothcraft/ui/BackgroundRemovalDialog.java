package com.clothcraft.ui;

import com.clothcraft.service.BackgroundRemover;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Lets the user remove the background of an uploaded image before it is printed.
 * <ul>
 *     <li><b>Auto remove</b> clears everything around the picture that has the border's color;</li>
 *     <li><b>Magic eraser</b>: click an area to remove it and similar connected colors;</li>
 *     <li><b>Eraser / Restore brush</b>: paint by hand, for busy photo backgrounds;</li>
 *     <li>the tolerance controls how similar a color must be; Undo goes back one step.</li>
 * </ul>
 * Transparent parts are shown with a checkerboard.
 */
public class BackgroundRemovalDialog extends JDialog {

    /** What the user decided. */
    public enum Choice { CANCEL, ORIGINAL, EDITED }

    private enum Tool { MAGIC, ERASE, RESTORE }

    private static final int MAX_SIZE = 1200;

    private final BackgroundRemover remover = new BackgroundRemover();
    private final BufferedImage original;
    private BufferedImage current;
    private final Deque<BufferedImage> undo = new ArrayDeque<>();
    private Tool tool = Tool.MAGIC;
    private final JSlider tolerance = new JSlider(1, 60, 16);
    private final JSlider brush = new JSlider(4, 80, 22);
    private final JCheckBox smooth = new JCheckBox("Smooth edges", true);
    private final JCheckBox trim = new JCheckBox("Trim empty space", true);
    private final JCheckBox oneInk = new JCheckBox("One ink colour (recolourable)");
    private final FlatButton undoButton = new FlatButton("Undo", Icons.of(Icons.Kind.UNDO, 14, Theme.TEXT), FlatButton.Style.GHOST);
    private final JLabel status = Theme.muted(" ");
    private final Preview preview = new Preview();
    private Choice choice = Choice.CANCEL;

    public BackgroundRemovalDialog(Window owner, BufferedImage image, String name) {
        this(owner, image, name, false, false);
    }

    /**
     * @param autoRemove remove the background right away (used for AI pictures on white)
     * @param inkMode    start with "one ink colour" switched on
     */
    public BackgroundRemovalDialog(Window owner, BufferedImage image, String name, boolean autoRemove, boolean inkMode) {
        super(owner, "Remove background \u2013 " + name, ModalityType.APPLICATION_MODAL);
        this.original = fit(image);
        this.current = copy(original);

        JPanel tools = new JPanel();
        tools.setLayout(new BoxLayout(tools, BoxLayout.Y_AXIS));
        tools.setBackground(Theme.LIGHT_BG);
        tools.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        tools.setPreferredSize(new Dimension(300, 10));

        FlatButton auto = new FlatButton("Auto remove background", Icons.sparkle(16, java.awt.Color.WHITE), FlatButton.Style.ACCENT);
        auto.addActionListener(e -> autoRemove());
        JPanel autoRow = new JPanel(new GridLayout(1, 1));
        autoRow.setOpaque(false);
        autoRow.add(auto);
        autoRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        tools.add(left(autoRow));
        tools.add(Box.createVerticalStrut(6));
        tools.add(left(Theme.muted("<html>Best for plain or studio backgrounds.</html>")));
        tools.add(Box.createVerticalStrut(16));

        tools.add(left(Theme.caption("Tools")));
        tools.add(Box.createVerticalStrut(8));
        JPanel toolRow = new JPanel(new GridLayout(1, 3, 6, 0));
        toolRow.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        toolRow.add(toolButton("Magic", Tool.MAGIC, group, true));
        toolRow.add(toolButton("Erase", Tool.ERASE, group, false));
        toolRow.add(toolButton("Restore", Tool.RESTORE, group, false));
        toolRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        tools.add(left(toolRow));
        tools.add(Box.createVerticalStrut(6));
        tools.add(left(Theme.muted("<html>Magic: click an area to remove it.<br>"
                + "Erase / Restore: paint with the mouse.</html>")));
        tools.add(Box.createVerticalStrut(14));

        tools.add(left(new JLabel("Tolerance")));
        tools.add(left(styled(tolerance)));
        tools.add(Box.createVerticalStrut(8));
        tools.add(left(new JLabel("Brush size")));
        tools.add(left(styled(brush)));
        tools.add(Box.createVerticalStrut(8));
        smooth.setOpaque(false);
        trim.setOpaque(false);
        oneInk.setOpaque(false);
        oneInk.setSelected(inkMode);
        oneInk.setToolTipText("Turns the picture into one colour that you can change later (Layers \u203A Ink colour)");
        tools.add(left(smooth));
        tools.add(left(trim));
        tools.add(left(oneInk));
        tools.add(Box.createVerticalStrut(12));

        JPanel undoRow = new JPanel(new GridLayout(1, 2, 6, 0));
        undoRow.setOpaque(false);
        FlatButton reset = new FlatButton("Reset", FlatButton.Style.GHOST);
        undoButton.addActionListener(e -> {
            if (!undo.isEmpty()) {
                current = undo.pop();
                changed();
            }
        });
        reset.addActionListener(e -> {
            push();
            current = copy(original);
            changed();
        });
        undoRow.add(undoButton);
        undoRow.add(reset);
        undoRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        tools.add(left(undoRow));
        tools.add(Box.createVerticalGlue());
        tools.add(left(status));

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        FlatButton keep = new FlatButton("Use original", FlatButton.Style.GHOST);
        FlatButton apply = new FlatButton("Apply", FlatButton.Style.ACCENT);
        cancel.addActionListener(e -> close(Choice.CANCEL));
        keep.addActionListener(e -> close(Choice.ORIGINAL));
        apply.addActionListener(e -> close(Choice.EDITED));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        buttons.setBackground(Theme.LIGHT_BG);
        buttons.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));
        buttons.add(cancel);
        buttons.add(keep);
        buttons.add(apply);

        JPanel content = new JPanel(new BorderLayout());
        content.add(preview, BorderLayout.CENTER);
        content.add(tools, BorderLayout.EAST);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(980, 680);
        setLocationRelativeTo(owner);
        if (autoRemove) {
            autoRemove();
        }
        changed();
    }

    /** Shows the dialog and returns what the user chose. */
    public Choice showDialog() {
        setVisible(true);
        return choice;
    }

    /** The edited image (trimmed if that option is on). */
    public BufferedImage getResult() {
        BufferedImage result = trim.isSelected() ? remover.trim(current) : current;
        return oneInk.isSelected() ? remover.toInkMask(result) : result;
    }

    /** True if the result is a one-colour ink mask (the print then gets an ink colour). */
    public boolean isOneInk() {
        return oneInk.isSelected();
    }

    private void close(Choice c) {
        choice = c;
        dispose();
    }

    private JToggleButton toolButton(String text, Tool t, ButtonGroup group, boolean selected) {
        JToggleButton b = new JToggleButton(text, selected) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (isSelected()) {
                    g.setPaint(Theme.accentPaint(0, getWidth()));
                } else {
                    g.setColor(Theme.CARD);
                }
                g.fill(new java.awt.geom.RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
                g.setColor(isSelected() ? new Color(255, 255, 255, 30) : Theme.BORDER);
                g.draw(new java.awt.geom.RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 10, 10));
                g.dispose();
                setForeground(isSelected() ? Color.WHITE : Theme.TEXT);
                super.paintComponent(g0);
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setFont(Theme.SMALL);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> {
            tool = t;
            preview.repaint();
        });
        group.add(b);
        return b;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private static JSlider styled(JSlider s) {
        s.setOpaque(false);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        return s;
    }

    private double tol() {
        return tolerance.getValue() / 100.0;
    }

    private void autoRemove() {
        push();
        current = remover.removeFromEdges(current, tol(), smooth.isSelected());
        changed();
    }

    private void push() {
        undo.push(copy(current));
        while (undo.size() > 25) {
            undo.removeLast();
        }
    }

    private void changed() {
        undoButton.setEnabled(!undo.isEmpty());
        status.setText(String.format("%.0f%% of the image is transparent", BackgroundRemover.transparentShare(current) * 100));
        preview.repaint();
    }

    private static BufferedImage fit(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        double s = Math.min(1, (double) MAX_SIZE / Math.max(w, h));
        int nw = Math.max(1, (int) (w * s));
        int nh = Math.max(1, (int) (h * s));
        BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, nw, nh, null);
        g.dispose();
        return out;
    }

    private static BufferedImage copy(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /** The image on a checkerboard; handles the clicks and brush strokes. */
    private class Preview extends JPanel {
        private double scale = 1;
        private double ox, oy;
        private Point2D mouse;

        Preview() {
            setBackground(Theme.DARK_BG);
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    int[] p = toImage(e.getX(), e.getY());
                    if (tool == Tool.MAGIC) {
                        push();
                        current = remover.removeRegion(current, p[0], p[1], tol(), smooth.isSelected());
                        changed();
                    } else {
                        push();
                        paintBrush(p[0], p[1]);
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    mouse = new Point2D.Double(e.getX(), e.getY());
                    if (tool != Tool.MAGIC) {
                        int[] p = toImage(e.getX(), e.getY());
                        paintBrush(p[0], p[1]);
                    }
                    repaint();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (tool != Tool.MAGIC) {
                        changed();
                    }
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    mouse = new Point2D.Double(e.getX(), e.getY());
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    mouse = null;
                    repaint();
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
            setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        }

        private int[] toImage(int x, int y) {
            return new int[]{(int) ((x - ox) / scale), (int) ((y - oy) / scale)};
        }

        private void paintBrush(int cx, int cy) {
            int r = (int) (brush.getValue() / scale / 2);
            for (int y = Math.max(0, cy - r); y <= Math.min(current.getHeight() - 1, cy + r); y++) {
                for (int x = Math.max(0, cx - r); x <= Math.min(current.getWidth() - 1, cx + r); x++) {
                    double d = Math.hypot(x - cx, y - cy);
                    if (d > r) {
                        continue;
                    }
                    if (tool == Tool.ERASE) {
                        int argb = current.getRGB(x, y);
                        double edge = Math.min(1, Math.max(0, (d - r * 0.7) / (r * 0.3))); // soft brush edge
                        int alpha = (int) Math.min(argb >>> 24, (argb >>> 24) * edge);
                        current.setRGB(x, y, (alpha << 24) | (argb & 0xFFFFFF));
                    } else {
                        current.setRGB(x, y, original.getRGB(x, y));
                    }
                }
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int pad = 24;
            scale = Math.min((getWidth() - 2.0 * pad) / current.getWidth(), (getHeight() - 2.0 * pad) / current.getHeight());
            int w = (int) (current.getWidth() * scale);
            int h = (int) (current.getHeight() * scale);
            ox = (getWidth() - w) / 2.0;
            oy = (getHeight() - h) / 2.0;
            int cell = 12;
            for (int y = 0; y < h; y += cell) {
                for (int x = 0; x < w; x += cell) {
                    g.setColor(((x / cell + y / cell) % 2 == 0) ? new Color(0x2C3039) : new Color(0x23262D));
                    g.fillRect((int) ox + x, (int) oy + y, Math.min(cell, w - x), Math.min(cell, h - y));
                }
            }
            g.drawImage(current, (int) ox, (int) oy, w, h, null);
            if (mouse != null && tool != Tool.MAGIC) {
                double r = brush.getValue() / 2.0;
                g.setColor(tool == Tool.ERASE ? new Color(200, 40, 40) : Theme.ACCENT);
                g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Double(mouse.getX() - r, mouse.getY() - r, 2 * r, 2 * r));
            }
            g.dispose();
        }
    }
}
