package com.clothcraft.ui;

import com.clothcraft.command.MoveStickerCommand;
import com.clothcraft.command.RemoveStickerCommand;
import com.clothcraft.command.ResizeStickerCommand;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.PatternSizes;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.TransferHandler;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The design editor: the flat sewing-pattern pieces of the shirt on a dark cutting mat.
 * Prints are placed directly on the pieces, so the front, the back and both sleeves can
 * all be decorated.
 * <ul>
 *     <li>click a piece to print on it (it becomes the active print area);</li>
 *     <li>click a print to select it, drag to move, drag a corner handle or use the mouse
 *     wheel to resize, arrow keys to nudge, Delete to remove;</li>
 *     <li>double-click a piece (or use the tabs) to zoom in on it;</li>
 *     <li>drop an image file on a piece to upload it there.</li>
 * </ul>
 * Every piece shows its real size in cm for the chosen shirt size.
 */
public class PatternPanel extends JPanel {

    private static final int RULER = 28;
    private static final Color PIECE_LABEL = new Color(0xD6DDD9);

    private final DesignController controller;
    private final SelectionModel selection;
    private final PatternSizes sizes = new PatternSizes();
    private final Board board = new Board();
    private final Map<PrintArea, FlatButton> tabs = new EnumMap<>(PrintArea.class);
    private final FlatButton allTab = new FlatButton("All pieces", FlatButton.Style.DARK);
    private Runnable onLiveChange = () -> { };
    private PrintActions actions;
    private BiConsumer<File, PrintArea> onFileDropped = (f, a) -> { };

    /** null = all pieces, otherwise the one piece that is zoomed in. */
    private PrintArea focus;
    /** Grid, rulers, centre lines and measurements (Studio › Pattern markings). */
    private boolean markings = true;

    /** Shows or hides the grid, rulers, centre lines and measurements. */
    public void setMarkings(boolean on) {
        markings = on;
        repaint();
        board.repaint();
    }

    /** One drawn piece: its area (null for pieces without prints), shape and placement. */
    /** Which colour zone a trim piece belongs to (null for print pieces and pockets). */
    private static com.clothcraft.model.ColorZone zoneOf(PieceView v) {
        if (v.area() != null) {
            return null;
        }
        String n = v.name();
        if (n.startsWith("Cuff")) {
            return com.clothcraft.model.ColorZone.CUFFS;
        }
        if (n.startsWith("Hem")) {
            return com.clothcraft.model.ColorZone.HEM;
        }
        if (n.startsWith("Neck rib") || n.startsWith("Collar") || n.startsWith("Placket")) {
            return com.clothcraft.model.ColorZone.COLLAR;
        }
        return null;
    }

    private static final int[] ZONE_COLOURS = {0xFFFFFF, 0x1C1C1C, 0x1F2A44, 0xA3262A, 0x5B7553, 0xD9792B, 0xF5C518, 0x8B5CF6};

    /** A small colour menu for a trim piece (collar, cuffs, hem strip). */
    private void showZoneColours(com.clothcraft.model.ColorZone zone, int x, int y) {
        javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
        JPanel box = new JPanel(new BorderLayout(0, 6));
        box.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
        box.setOpaque(false);
        javax.swing.JLabel title = new javax.swing.JLabel(zone.getDisplayName() + " colour");
        title.setForeground(Theme.TEXT);
        title.setFont(Theme.BOLD);
        box.add(title, BorderLayout.NORTH);
        JPanel row = new JPanel(new java.awt.GridLayout(1, 0, 2, 0));
        row.setOpaque(false);
        Shirt shirt = controller.getModel().getShirt();
        Integer own = shirt.getZoneColorOverride(zone);
        FlatButton same = new FlatButton(zone == com.clothcraft.model.ColorZone.CUFFS ? "Like sleeves" : "Like body",
                FlatButton.Style.GHOST);
        same.setFont(Theme.SMALL);
        same.addActionListener(e -> {
            menu.setVisible(false);
            controller.execute(new com.clothcraft.command.ChangeBlockColorCommand(controller.getModel(), zone, null));
        });
        row.add(same);
        for (int rgb : ZONE_COLOURS) {
            SwatchButton b = new SwatchButton(new Color(rgb), String.format("#%06X", rgb));
            b.setSelectedSwatch(own != null && own == rgb);
            b.addActionListener(e -> {
                menu.setVisible(false);
                controller.execute(new com.clothcraft.command.ChangeBlockColorCommand(controller.getModel(), zone, rgb));
            });
            row.add(b);
        }
        SwatchButton custom = new SwatchButton(null, "Custom colour...");
        custom.addActionListener(e -> {
            menu.setVisible(false);
            Color c = javax.swing.JColorChooser.showDialog(this, zone.getDisplayName() + " colour",
                    new Color(shirt.getZoneColorRgb(zone)));
            if (c != null) {
                controller.execute(new com.clothcraft.command.ChangeBlockColorCommand(controller.getModel(), zone, c.getRGB()));
            }
        });
        row.add(custom);
        box.add(row, BorderLayout.CENTER);
        menu.add(box);
        menu.show(board, x, y);
    }

    /** Printed size of the inside label piece in cm. */
    private String labelSize(Size size) {
        return cm(Math.round(sizes.toCm(PrintArea.LABEL_WIDTH, size)), Math.round(sizes.toCm(PrintArea.LABEL_HEIGHT, size)), 1)
                .replace("cut 1", "printed inside");
    }

    private record PieceView(PrintArea area, Shape shape, AffineTransform transform, String name, String label) {
    }

    private final List<PieceView> views = new ArrayList<>();
    private PrintArea hover;

    // drag state
    private Sticker dragged;
    private boolean resizing;
    private boolean rotating;
    /** 0 = not stretching, 1 = width (side handles), 2 = height (top / bottom handles). */
    private int stretching;
    private double startStretch;
    private double startRotation;
    private double rotateOffset;
    private Point2D rotateCentre = new Point2D.Double();
    private double startX, startY, startScale, grabDx, grabDy, startDistance;
    private boolean changed;

    public PatternPanel(DesignController controller, SelectionModel selection) {
        super(new BorderLayout());
        this.controller = controller;
        this.selection = selection;
        setBackground(Theme.DARK_BG);
        setPreferredSize(new Dimension(560, 640));

        JPanel tabBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 8));
        tabBar.setBackground(Theme.DARK_PANEL);
        allTab.addActionListener(e -> setFocus(null));
        tabBar.add(allTab);
        for (PrintArea area : PrintArea.values()) {
            FlatButton tab = new FlatButton(area.getDisplayName(), FlatButton.Style.DARK);
            tab.addActionListener(e -> {
                selection.setActiveArea(area);
                setFocus(area);
            });
            tabs.put(area, tab);
            tabBar.add(tab);
        }
        add(tabBar, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);

        controller.getModel().addListener(shirt -> {
            boolean sleeves = shirt.getSleeves() != SleeveType.SLEEVELESS;
            if (!sleeves && selection.getActiveArea().isSleeve()) {
                selection.setActiveArea(PrintArea.FRONT);
            }
            if (!sleeves && focus != null && focus.isSleeve()) {
                setFocus(null);
            }
            updateTabs();
            board.repaint();
        });
        selection.addListener(s -> board.repaint());
        selection.addAreaListener(a -> {
            if (focus != null && focus != a) {
                setFocus(a);
            }
            updateTabs();
            board.repaint();
        });
        updateTabs();
    }

    /** Called while a print is dragged, so the 3D view can follow live. */
    public void setOnLiveChange(Runnable onLiveChange) {
        this.onLiveChange = onLiveChange;
    }

    /** Copy / paste / delete / right-click menu. */
    public void setActions(PrintActions actions) {
        this.actions = actions;
    }

    /** Called when an image file is dropped on a piece. */
    public void setOnFileDropped(BiConsumer<File, PrintArea> onFileDropped) {
        this.onFileDropped = onFileDropped;
    }

    public void setFocus(PrintArea area) {
        focus = area;
        updateTabs();
        board.repaint();
    }

    private void updateTabs() {
        boolean sleeves = controller.getModel().getShirt().getSleeves() != SleeveType.SLEEVELESS;
        allTab.setActive(focus == null);
        for (Map.Entry<PrintArea, FlatButton> e : tabs.entrySet()) {
            e.getValue().setActive(focus == e.getKey());
            e.getValue().setEnabled(!e.getKey().isSleeve() || sleeves);
            e.getValue().setToolTipText(e.getKey().isSleeve() && !sleeves
                    ? "Choose short or long sleeves to print on a sleeve" : "Zoom in on the " + e.getKey().getDisplayName().toLowerCase());
        }
    }

    // ================================================================== the board

    private class Board extends JPanel {

        Board() {
            setBackground(Theme.DARK_BG);
            setFocusable(true);
            installMouse();
            installKeys();
            installDrop();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (markings) {
                paintGrid(g);
            }
            Shirt shirt = controller.getModel().getShirt();
            layoutPieces(shirt, g);
            for (PieceView v : views) {
                paintPiece(g, v, shirt);
            }
            paintSelection(g);
            double pxPerCm = views.isEmpty() ? 2 : views.get(0).transform().getScaleX()
                    * PatternSizes.FRONT_WIDTH_UNITS / sizes.frontWidth(shirt.getSize());
            if (markings) {
                paintRuler(g, pxPerCm);
            }
            paintChip(g, "Size " + shirt.getSize() + "  ·  cm  ·  printing on: "
                    + selection.getActiveArea().getDisplayName());
            g.dispose();
        }

        private void paintGrid(Graphics2D g) {
            g.setColor(new Color(255, 255, 255, 8));
            for (int x = RULER; x < getWidth(); x += 24) {
                g.drawLine(x, 0, x, getHeight());
            }
            for (int y = 0; y < getHeight(); y += 24) {
                g.drawLine(RULER, y, getWidth(), y);
            }
        }

        private void paintPiece(Graphics2D g, PieceView v, Shirt shirt) {
            Graphics2D pg = (Graphics2D) g.create();
            pg.transform(v.transform());
            Shape shape = v.shape();
            if (v.area() == PrintArea.LABEL) {
                ShirtPainter.paintInsideLabel(pg, shirt, shape);
            } else if (v.area() == PrintArea.FRONT) {
                ShirtPainter.paintFront(pg, shirt);
            } else if (v.area() == PrintArea.BACK) {
                ShirtPainter.paintBack(pg, shirt);
            } else if (v.area() != null) {
                ShirtPainter.paintSleeve(pg, shirt, v.area(), shape);
            } else {
                // trim pieces show their zone colour; pockets have the body colour
                com.clothcraft.model.ColorZone zone = zoneOf(v);
                int rgb = zone == null ? shirt.getColorRgb() : shirt.getZoneColorRgb(zone);
                ShirtPainter.fill(pg, shape, ShirtPainter.shade(new Color(rgb), 0.95), shirt);
            }
            Rectangle2D b = shape.getBounds2D();
            pg.setColor(new Color(255, 255, 255, 55));
            pg.setStroke(new BasicStroke((float) (0.9 / v.transform().getScaleX()), BasicStroke.CAP_BUTT,
                    BasicStroke.JOIN_MITER, 10f, new float[]{(float) (4 / v.transform().getScaleX()),
                    (float) (3 / v.transform().getScaleX())}, 0f));
            if (markings) {
                pg.draw(new Line2D.Double(b.getCenterX(), b.getMinY() + 4, b.getCenterX(), b.getMaxY() - 4)); // grainline / centre
            }
            pg.dispose();

            Shape screen = v.transform().createTransformedShape(shape);
            boolean active = v.area() != null && v.area() == selection.getActiveArea();
            if (active) {
                g.setColor(new Color(139, 92, 246, 80));
                g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(screen);
                g.setColor(Theme.ACCENT);
                g.setStroke(new BasicStroke(2f));
            } else if (v.area() != null && v.area() == hover) {
                g.setColor(new Color(255, 255, 255, 190));
                g.setStroke(new BasicStroke(1.6f));
            } else {
                g.setColor(new Color(255, 255, 255, 100));
                g.setStroke(new BasicStroke(1.1f));
            }
            g.draw(screen);

            Rectangle2D sb = screen.getBounds2D();
            if (v.area() != null && shirt.getStickers(v.area()).isEmpty() && (active || v.area() == hover)) {
                String hint = active ? "Add a graphic, text or drop an image" : "Click to print here";
                g.setFont(Theme.SMALL);
                FontMetrics fm = g.getFontMetrics();
                int tw = fm.stringWidth(hint) + 16;
                if (tw < sb.getWidth() + 30) {
                    float tx = (float) (sb.getCenterX() - tw / 2.0);
                    float ty = (float) (v.area().isSleeve() ? sb.getCenterY() : sb.getMinY() + sb.getHeight() * 0.42);
                    g.setColor(new Color(20, 24, 22, 170));
                    g.fill(new RoundRectangle2D.Double(tx, ty - 14, tw, 22, 22, 22));
                    g.setColor(Color.WHITE);
                    g.drawString(hint, tx + 8, ty + 1);
                }
            }
            drawLabel(g, v.name(), markings ? v.label() : "", sb.getCenterX(), sb.getMaxY() + 16);
        }

        private void paintSelection(Graphics2D g) {
            Sticker s = selection.getSelected();
            PieceView v = viewOf(s == null ? null : s.getArea());
            if (s == null || v == null) {
                return;
            }
            Shape r = v.transform().createTransformedShape(ShirtPainter.stickerBounds(s));
            Rectangle2D b = r.getBounds2D();
            g.setColor(ShirtPainter.SELECTION);
            g.setStroke(new BasicStroke(1.4f));
            g.draw(b);
            for (Point2D c : corners(b)) {
                Rectangle2D handle = new Rectangle2D.Double(c.getX() - 4.5, c.getY() - 4.5, 9, 9);
                g.setColor(Color.WHITE);
                g.fill(handle);
                g.setColor(ShirtPainter.SELECTION);
                g.draw(handle);
            }
            // side handles: stretch only the width or only the height
            Point2D[] edges = edgeMids(b);
            for (int i = 0; i < edges.length; i++) {
                Point2D c = edges[i];
                java.awt.geom.RoundRectangle2D handle = i < 2
                        ? new java.awt.geom.RoundRectangle2D.Double(c.getX() - 3.5, c.getY() - 8, 7, 16, 6, 6)
                        : new java.awt.geom.RoundRectangle2D.Double(c.getX() - 8, c.getY() - 3.5, 16, 7, 6, 6);
                g.setColor(Color.WHITE);
                g.fill(handle);
                g.setColor(ShirtPainter.SELECTION);
                g.draw(handle);
            }
            String size = String.format("%d × %d cm",
                    sizes.toCm(ShirtPainter.stickerBounds(s).getWidth(), controller.getModel().getShirt().getSize()),
                    sizes.toCm(ShirtPainter.stickerBounds(s).getHeight(), controller.getModel().getShirt().getSize()));
            QualityCheck.Result q = QualityCheck.of(s, controller.getModel().getShirt().getSize());
            Color pill = ShirtPainter.SELECTION;
            if (q != null) {
                size += " · " + q.shortText();
                if (q.grade() == com.clothcraft.service.PrintQuality.Grade.LOW
                        || q.grade() == com.clothcraft.service.PrintQuality.Grade.OK) {
                    pill = new Color(q.grade().getRgb());
                    size += q.grade() == com.clothcraft.service.PrintQuality.Grade.LOW ? " · blurry" : "";
                }
            }
            g.setFont(Theme.SMALL);
            FontMetrics fm = g.getFontMetrics();
            int tw = fm.stringWidth(size) + 12;
            g.setColor(pill);
            g.fill(new RoundRectangle2D.Double(b.getCenterX() - tw / 2.0, b.getMaxY() + 6, tw, 18, 8, 8));
            g.setColor(Color.WHITE);
            g.drawString(size, (float) (b.getCenterX() - tw / 2.0 + 6), (float) b.getMaxY() + 19);
            paintPrintButtons(g, b);
            // rotate handle: a line down from the box to a round handle with a turning arrow
            java.awt.geom.Ellipse2D rh = rotateHandle(b);
            g.setColor(ShirtPainter.SELECTION);
            g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f, 3f}, 0f));
            g.draw(new Line2D.Double(b.getCenterX(), b.getMaxY() + 25, b.getCenterX(), rh.getMinY()));
            g.setColor(new Color(0x262B35));
            g.fill(rh);
            g.setColor(ShirtPainter.SELECTION);
            g.setStroke(new BasicStroke(1.4f));
            g.draw(rh);
            Icons.of(Icons.Kind.ROTATE_RIGHT, 14, Color.WHITE).paintIcon(this, g, (int) rh.getX() + 3, (int) rh.getY() + 3);
        }

        /** Two round buttons above the selected print: duplicate and delete. */
        private void paintPrintButtons(Graphics2D g, Rectangle2D b) {
            java.awt.geom.Ellipse2D[] buttons = printButtons(b);
            // duplicate
            g.setColor(new Color(0x262B35));
            g.fill(buttons[0]);
            g.setColor(Theme.BORDER_STRONG);
            g.draw(buttons[0]);
            double cx = buttons[0].getCenterX(), cy = buttons[0].getCenterY();
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1.4f));
            g.draw(new RoundRectangle2D.Double(cx - 5, cy - 3, 7, 7, 2, 2));
            g.draw(new RoundRectangle2D.Double(cx - 2, cy - 6, 7, 7, 2, 2));
            // delete
            g.setPaint(new java.awt.GradientPaint((float) buttons[1].getMinX(), 0, new Color(0xEF4444),
                    (float) buttons[1].getMaxX(), 0, Theme.ACCENT_2));
            g.fill(buttons[1]);
            cx = buttons[1].getCenterX();
            cy = buttons[1].getCenterY();
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(cx - 4, cy - 4, cx + 4, cy + 4));
            g.draw(new Line2D.Double(cx - 4, cy + 4, cx + 4, cy - 4));
            g.setStroke(new BasicStroke(1f));
        }

        private void paintRuler(Graphics2D g, double pxPerCm) {
            g.setColor(Theme.DARK_PANEL);
            g.fillRect(0, 0, RULER, getHeight());
            g.setColor(new Color(255, 255, 255, 25));
            g.drawLine(RULER - 1, 0, RULER - 1, getHeight());
            g.setFont(Theme.BASE.deriveFont(9f));
            int cm = 0;
            double top = views.isEmpty() ? 20 : views.stream()
                    .mapToDouble(v -> v.transform().createTransformedShape(v.shape()).getBounds2D().getMinY())
                    .min().orElse(20);
            int labelEvery = pxPerCm > 6 ? 5 : 10;
            for (double y = top; y < getHeight() && pxPerCm > 0.5; y += pxPerCm, cm++) {
                boolean major = cm % labelEvery == 0;
                g.setColor(new Color(255, 255, 255, major ? 120 : 50));
                int len = major ? 12 : cm % 5 == 0 ? 8 : 4;
                if (pxPerCm > 2.2 || cm % 5 == 0) {
                    g.drawLine(RULER - len, (int) y, RULER - 1, (int) y);
                }
                if (major) {
                    g.setColor(Theme.DARK_MUTED);
                    AffineTransform old = g.getTransform();
                    g.rotate(-Math.PI / 2, 10, y + 3);
                    g.drawString(String.valueOf(cm), 10f, (float) y + 3);
                    g.setTransform(old);
                }
            }
        }

        private void paintChip(Graphics2D g, String text) {
            g.setFont(Theme.SMALL);
            FontMetrics fm = g.getFontMetrics();
            int w = fm.stringWidth(text) + 20;
            int h = 24;
            int x = (getWidth() + RULER - w) / 2;
            int y = getHeight() - h - 10;
            g.setColor(Theme.DARK_PANEL);
            g.fill(new RoundRectangle2D.Double(x, y, w, h, h, h));
            g.setColor(Theme.DARK_TEXT);
            g.drawString(text, x + 10, y + 16);
        }

        private void drawLabel(Graphics2D g, String name, String label, double cx, double y) {
            g.setFont(Theme.BASE.deriveFont(Font.BOLD, 11.5f));
            g.setColor(PIECE_LABEL);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(name, (float) (cx - fm.stringWidth(name) / 2.0), (float) y);
            g.setFont(Theme.BASE.deriveFont(10.5f));
            g.setColor(Theme.DARK_MUTED);
            fm = g.getFontMetrics();
            g.drawString(label, (float) (cx - fm.stringWidth(label) / 2.0), (float) y + 14);
        }

        // -------------------------------------------------------------- mouse

        private void installMouse() {
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();
                    PieceView v = pieceAt(e.getPoint());
                    Sticker sel = selection.getSelected();
                    // the round buttons above the selected print
                    if (sel != null && actions != null && javax.swing.SwingUtilities.isLeftMouseButton(e)) {
                        PieceView sv = viewOf(sel.getArea());
                        if (sv != null) {
                            java.awt.geom.Ellipse2D[] buttons = printButtons(
                                    sv.transform().createTransformedShape(ShirtPainter.stickerBounds(sel)).getBounds2D());
                            if (buttons[0].contains(e.getPoint())) {
                                actions.duplicate();
                                return;
                            }
                            if (buttons[1].contains(e.getPoint())) {
                                actions.delete();
                                return;
                            }
                            // the round rotate handle below the print: turn it freely (even upside down)
                            Rectangle2D sb = sv.transform().createTransformedShape(ShirtPainter.stickerBounds(sel)).getBounds2D();
                            if (rotateHandle(sb).contains(e.getPoint())) {
                                rotating = true;
                                dragged = sel;
                                changed = false;
                                startRotation = sel.getRotation();
                                rotateCentre = new Point2D.Double(sb.getCenterX(), sb.getCenterY());
                                rotateOffset = startRotation - screenAngle(e.getPoint());
                                return;
                            }
                        }
                    }
                    if (javax.swing.SwingUtilities.isRightMouseButton(e) && actions != null) {
                        Sticker target = null;
                        if (v != null && v.area() != null) {
                            selection.setActiveArea(v.area());
                            target = stickerAt(v.area(), toLocal(v, e.getPoint()));
                        }
                        actions.menuFor(target).show(Board.this, e.getX(), e.getY());
                        return;
                    }
                    // 1a. a side handle: stretch the width or the height only
                    if (sel != null && edgeHandle(sel, e.getPoint()) != 0) {
                        stretching = edgeHandle(sel, e.getPoint());
                        dragged = sel;
                        changed = false;
                        startScale = sel.getScale();
                        startStretch = sel.getStretch();
                        return;
                    }
                    // 1b. a corner handle of the selected print: resize
                    if (sel != null && onHandle(sel, e.getPoint())) {
                        PieceView sv = viewOf(sel.getArea());
                        Point2D p = toLocal(sv, e.getPoint());
                        startDrag(sel, p, true);
                        return;
                    }
                    if (v != null && v.area() == null && zoneOf(v) != null) {
                        showZoneColours(zoneOf(v), e.getX(), e.getY());
                        return;
                    }
                    if (v == null || v.area() == null) {
                        selection.setSelected(null);
                        return;
                    }
                    selection.setActiveArea(v.area());
                    Point2D p = toLocal(v, e.getPoint());
                    Sticker hit = stickerAt(v.area(), p);
                    selection.setSelected(hit);
                    if (hit != null) {
                        startDrag(hit, p, false);
                    }
                }

                @Override
                public void mouseDragged(MouseEvent e) {
                    if (dragged == null) {
                        return;
                    }
                    if (stretching != 0) {
                        stretchTo(dragged, toLocal(viewOf(dragged.getArea()), e.getPoint()));
                        changed = true;
                        repaint();
                        onLiveChange.run();
                        return;
                    }
                    if (rotating) {
                        double deg = screenAngle(e.getPoint()) + rotateOffset;
                        if (e.isShiftDown()) {
                            deg = Math.round(deg / 15) * 15.0; // Shift: steps of 15°
                        }
                        dragged.setRotation(deg);
                        changed = true;
                        repaint();
                        onLiveChange.run();
                        return;
                    }
                    Point2D p = toLocal(viewOf(dragged.getArea()), e.getPoint());
                    if (resizing) {
                        double d = Math.hypot(p.getX() - dragged.getX(), p.getY() - dragged.getY());
                        dragged.setScale(startScale * d / Math.max(1, startDistance));
                    } else {
                        dragged.setPosition(p.getX() - grabDx, p.getY() - grabDy);
                    }
                    changed = true;
                    repaint();
                    onLiveChange.run();
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (dragged != null && changed) {
                        Sticker s = dragged;
                        if (stretching != 0) {
                            double toScale = s.getScale(), toStretch = s.getStretch();
                            s.setScale(startScale);
                            s.setStretch(startStretch);
                            controller.execute(com.clothcraft.command.EditStickerCommand.stretch(controller.getModel(), s,
                                    toScale, toStretch));
                        } else if (rotating) {
                            double to = s.getRotation();
                            s.setRotation(startRotation);
                            controller.execute(com.clothcraft.command.EditStickerCommand.setRotation(controller.getModel(), s, to));
                        } else if (resizing) {
                            double newScale = s.getScale();
                            s.setScale(startScale);
                            controller.execute(new ResizeStickerCommand(controller.getModel(), s, newScale));
                        } else {
                            double toX = s.getX();
                            double toY = s.getY();
                            s.setPosition(startX, startY);
                            controller.execute(new MoveStickerCommand(controller.getModel(), s, startX, startY, toX, toY));
                        }
                    }
                    dragged = null;
                    resizing = false;
                    rotating = false;
                    stretching = 0;
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        PieceView v = pieceAt(e.getPoint());
                        // double-click a text: edit it right here
                        if (v != null && v.area() != null && actions != null
                                && stickerAt(v.area(), toLocal(v, e.getPoint())) instanceof com.clothcraft.model.TextSticker t) {
                            actions.editText(t, e.getLocationOnScreen());
                            return;
                        }
                        if (v != null && v.area() != null) {
                            setFocus(focus == null ? v.area() : null);
                        }
                    }
                }

                @Override
                public void mouseMoved(MouseEvent e) {
                    PieceView v = pieceAt(e.getPoint());
                    PrintArea newHover = v == null ? null : v.area();
                    if (newHover != hover) {
                        hover = newHover;
                        repaint();
                    }
                    Sticker sel = selection.getSelected();
                    int cursor = Cursor.DEFAULT_CURSOR;
                    PieceView selView = sel == null ? null : viewOf(sel.getArea());
                    if (selView != null) {
                        java.awt.geom.Ellipse2D[] buttons = printButtons(
                                selView.transform().createTransformedShape(ShirtPainter.stickerBounds(sel)).getBounds2D());
                        if (rotateHandle(selView.transform().createTransformedShape(ShirtPainter.stickerBounds(sel)).getBounds2D())
                                .contains(e.getPoint())) {
                            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                            setToolTipText("Drag to rotate (Shift: 15° steps)");
                            return;
                        }
                        if (buttons[0].contains(e.getPoint()) || buttons[1].contains(e.getPoint())) {
                            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                            setToolTipText(buttons[0].contains(e.getPoint()) ? "Duplicate (Ctrl+D)" : "Delete (Del)");
                            return;
                        }
                    }
                    setToolTipText(null);
                    if (v != null && zoneOf(v) != null) {
                        setToolTipText("Click to change the " + zoneOf(v).getDisplayName().toLowerCase() + " colour");
                        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                        return;
                    }
                    if (sel != null && edgeHandle(sel, e.getPoint()) != 0) {
                        cursor = edgeHandle(sel, e.getPoint()) == 1 ? Cursor.E_RESIZE_CURSOR : Cursor.N_RESIZE_CURSOR;
                        setToolTipText(edgeHandle(sel, e.getPoint()) == 1 ? "Drag to make it wider / narrower"
                                : "Drag to make it taller / flatter");
                    } else if (sel != null && onHandle(sel, e.getPoint())) {
                        cursor = Cursor.NE_RESIZE_CURSOR;
                    } else if (v != null && v.area() != null) {
                        cursor = stickerAt(v.area(), toLocal(v, e.getPoint())) != null ? Cursor.MOVE_CURSOR : Cursor.HAND_CURSOR;
                    }
                    setCursor(Cursor.getPredefinedCursor(cursor));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = null;
                    repaint();
                }

                @Override
                public void mouseWheelMoved(MouseWheelEvent e) {
                    PieceView v = pieceAt(e.getPoint());
                    Sticker target = (v == null || v.area() == null) ? null : stickerAt(v.area(), toLocal(v, e.getPoint()));
                    if (target == null) {
                        target = selection.getSelected();
                    }
                    if (target == null) {
                        return;
                    }
                    selection.setSelected(target);
                    double factor = e.getWheelRotation() < 0 ? 1.08 : 1 / 1.08;
                    double newScale = Math.max(Sticker.MIN_SCALE, Math.min(Sticker.MAX_SCALE, target.getScale() * factor));
                    if (newScale != target.getScale()) {
                        controller.execute(new ResizeStickerCommand(controller.getModel(), target, newScale));
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
            addMouseWheelListener(mouse);
        }

        private void startDrag(Sticker s, Point2D p, boolean resize) {
            dragged = s;
            resizing = resize;
            startX = s.getX();
            startY = s.getY();
            startScale = s.getScale();
            grabDx = p.getX() - s.getX();
            grabDy = p.getY() - s.getY();
            startDistance = Math.hypot(grabDx, grabDy);
            changed = false;
        }

        private void installKeys() {
            bind("DELETE", "delete", PatternPanel.this::deleteSelected);
            bind("BACK_SPACE", "delete", PatternPanel.this::deleteSelected);
            bind("ESCAPE", "deselect", () -> selection.setSelected(null));
            int[][] arrows = {{KeyEvent.VK_LEFT, -1, 0}, {KeyEvent.VK_RIGHT, 1, 0}, {KeyEvent.VK_UP, 0, -1}, {KeyEvent.VK_DOWN, 0, 1}};
            for (int[] a : arrows) {
                for (int shift = 0; shift <= 1; shift++) {
                    int step = shift == 1 ? 6 : 1;
                    KeyStroke key = KeyStroke.getKeyStroke(a[0], shift == 1 ? KeyEvent.SHIFT_DOWN_MASK : 0);
                    String name = "nudge" + a[0] + "_" + shift;
                    getInputMap(JComponent.WHEN_FOCUSED).put(key, name);
                    getActionMap().put(name, new AbstractAction() {
                        @Override
                        public void actionPerformed(ActionEvent e) {
                            Sticker s = selection.getSelected();
                            if (s != null) {
                                controller.execute(new MoveStickerCommand(controller.getModel(), s, s.getX(), s.getY(),
                                        s.getX() + a[1] * step, s.getY() + a[2] * step));
                            }
                        }
                    });
                }
            }
        }

        private void bind(String key, String name, Runnable action) {
            getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), name);
            getActionMap().put(name, new AbstractAction() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    action.run();
                }
            });
        }

        /** Image files can be dropped on a piece. */
        private void installDrop() {
            setTransferHandler(new TransferHandler() {
                @Override
                public boolean canImport(TransferSupport support) {
                    return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
                }

                @Override
                public boolean importData(TransferSupport support) {
                    try {
                        @SuppressWarnings("unchecked")
                        List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                        if (files.isEmpty()) {
                            return false;
                        }
                        PrintArea area = selection.getActiveArea();
                        if (support.isDrop()) {
                            PieceView v = pieceAt(support.getDropLocation().getDropPoint());
                            if (v != null && v.area() != null) {
                                area = v.area();
                            }
                        }
                        PrintArea target = area;
                        selection.setActiveArea(target);
                        javax.swing.SwingUtilities.invokeLater(() -> onFileDropped.accept(files.get(0), target));
                        return true;
                    } catch (Exception e) {
                        return false;
                    }
                }
            });
        }
    }

    private void deleteSelected() {
        if (actions != null) {
            actions.delete();
            return;
        }
        Sticker s = selection.getSelected();
        if (s != null) {
            selection.setSelected(null);
            controller.execute(new RemoveStickerCommand(controller.getModel(), s));
        }
    }

    // ================================================================== layout & hit testing

    private PieceView viewOf(PrintArea area) {
        if (area == null) {
            return null;
        }
        for (PieceView v : views) {
            if (v.area() == area) {
                return v;
            }
        }
        return null;
    }

    private PieceView pieceAt(Point p) {
        for (int i = views.size() - 1; i >= 0; i--) {
            PieceView v = views.get(i);
            Point2D local = toLocal(v, p);
            if (v.shape().contains(local) || (v.area() != null && v.shape().getBounds2D().contains(local)
                    && v.shape().intersects(local.getX() - 3, local.getY() - 3, 6, 6))) {
                return v;
            }
        }
        return null;
    }

    private static Point2D toLocal(PieceView v, Point p) {
        try {
            return v.transform().inverseTransform(new Point2D.Double(p.x, p.y), null);
        } catch (NoninvertibleTransformException e) {
            return new Point2D.Double(p.x, p.y);
        }
    }

    private Sticker stickerAt(PrintArea area, Point2D p) {
        List<Sticker> list = controller.getModel().getShirt().getStickers(area);
        for (int i = list.size() - 1; i >= 0; i--) {
            if (ShirtPainter.stickerBounds(list.get(i)).contains(p)) {
                return list.get(i);
            }
        }
        return null;
    }

    /**
     * Stretch while dragging a side handle: the mouse position is measured along the print's
     * own (rotated) axes, so it also works for turned prints.
     */
    private void stretchTo(Sticker s, Point2D p) {
        double rad = Math.toRadians(-s.getRotation());
        double dx = p.getX() - s.getX(), dy = p.getY() - s.getY();
        double lx = Math.abs(dx * Math.cos(rad) - dy * Math.sin(rad));
        double ly = Math.abs(dx * Math.sin(rad) + dy * Math.cos(rad));
        java.awt.image.BufferedImage base = StickerImages.baseImage(s);
        double aspect = base == null || base.getWidth() == 0 ? 1 : (double) base.getHeight() / base.getWidth();
        double height = Sticker.BASE_WIDTH * startScale * aspect * startStretch; // height before this drag
        if (stretching == 1) {
            double scale = Math.max(Sticker.MIN_SCALE, Math.min(Sticker.MAX_SCALE, 2 * lx / Sticker.BASE_WIDTH));
            s.setScale(scale);
            s.setStretch(height / (Sticker.BASE_WIDTH * scale * aspect)); // keep the height
        } else {
            s.setStretch(2 * ly / (Sticker.BASE_WIDTH * s.getScale() * aspect));
        }
    }

    /** Middle of the left, right, top and bottom side of a box. */
    private static Point2D[] edgeMids(Rectangle2D b) {
        return new Point2D[]{new Point2D.Double(b.getMinX(), b.getCenterY()), new Point2D.Double(b.getMaxX(), b.getCenterY()),
                new Point2D.Double(b.getCenterX(), b.getMinY()), new Point2D.Double(b.getCenterX(), b.getMaxY())};
    }

    /** 1 if p is on a left / right side handle (stretch the width), 2 for top / bottom (height), else 0. */
    private int edgeHandle(Sticker s, Point p) {
        PieceView v = viewOf(s.getArea());
        if (v == null) {
            return 0;
        }
        Rectangle2D b = v.transform().createTransformedShape(ShirtPainter.stickerBounds(s)).getBounds2D();
        Point2D[] m = edgeMids(b);
        for (int i = 0; i < m.length; i++) {
            if (Math.abs(m[i].getX() - p.x) <= 8 && Math.abs(m[i].getY() - p.y) <= 8) {
                return i < 2 ? 1 : 2;
            }
        }
        return 0;
    }

    private boolean onHandle(Sticker s, Point p) {
        PieceView v = viewOf(s.getArea());
        if (v == null) {
            return false;
        }
        Rectangle2D b = v.transform().createTransformedShape(ShirtPainter.stickerBounds(s)).getBounds2D();
        for (Point2D c : corners(b)) {
            if (Math.abs(c.getX() - p.x) <= 7 && Math.abs(c.getY() - p.y) <= 7) {
                return true;
            }
        }
        return false;
    }

    /** The round rotate handle of a selected print: below the box and its size label. */
    private static java.awt.geom.Ellipse2D rotateHandle(Rectangle2D b) {
        double d = 20;
        return new java.awt.geom.Ellipse2D.Double(b.getCenterX() - d / 2, b.getMaxY() + 30, d, d);
    }

    /** Angle of the mouse around the print's centre; 0° when the mouse is straight below it. */
    private double screenAngle(Point2D p) {
        return Math.toDegrees(Math.atan2(p.getY() - rotateCentre.getY(), p.getX() - rotateCentre.getX())) - 90;
    }

    /** Where the duplicate and delete buttons of a selected print are (above its top-right corner). */
    private static java.awt.geom.Ellipse2D[] printButtons(Rectangle2D b) {
        double d = 22;
        double y = b.getMinY() - d - 8;
        return new java.awt.geom.Ellipse2D[]{
                new java.awt.geom.Ellipse2D.Double(b.getMaxX() - 2 * d - 4, y, d, d),
                new java.awt.geom.Ellipse2D.Double(b.getMaxX() - d + 2, y, d, d)};
    }

    private static Point2D[] corners(Rectangle2D b) {
        return new Point2D[]{new Point2D.Double(b.getMinX(), b.getMinY()), new Point2D.Double(b.getMaxX(), b.getMinY()),
                new Point2D.Double(b.getMinX(), b.getMaxY()), new Point2D.Double(b.getMaxX(), b.getMaxY())};
    }

    /** Works out where every piece goes on the board for the current design and focus. */
    private void layoutPieces(Shirt shirt, Graphics2D g) {
        views.clear();
        Size size = shirt.getSize();
        double unitsPerCm = PatternSizes.FRONT_WIDTH_UNITS / sizes.frontWidth(size);
        boolean sleeves = shirt.getSleeves() != SleeveType.SLEEVELESS;
        double sleeveCm = shirt.getSleeves() == SleeveType.LONG ? sizes.longSleeveLength(size) : sizes.shortSleeveLength(size);
        String bodyLabel = cm(sizes.frontWidth(size), sizes.bodyLength(size), 1);
        String sleeveLabel = cm(sizes.sleeveWidth(size), sleeveCm, 1);
        Shape sleeveShape = sleeves ? ShirtPainter.sleevePieceShape(shirt.getSleeves()) : null;

        int boardW = board.getWidth();
        int boardH = board.getHeight();
        if (focus != null) {
            Shape shape = switch (focus) {
                case FRONT -> ShirtPainter.frontShape(shirt.getCollar());
                case BACK -> ShirtPainter.backShape();
                case LABEL -> ShirtPainter.labelShape();
                default -> sleeveShape;
            };
            if (shape == null) {
                focus = null;
            } else {
                Rectangle2D b = shape.getBounds2D();
                double scale = Math.min((boardW - RULER - 80) / b.getWidth(), (boardH - 110) / b.getHeight());
                AffineTransform t = new AffineTransform();
                t.translate(RULER + (boardW - RULER - b.getWidth() * scale) / 2, 24);
                t.scale(scale, scale);
                t.translate(-b.getX(), -b.getY());
                views.add(new PieceView(focus, shape, t, focus == PrintArea.LABEL ? "Back – inside (label)" : focus.getDisplayName(),
                        focus.isSleeve() ? sleeveLabel : focus == PrintArea.LABEL ? labelSize(size) : bodyLabel));
                return;
            }
        }

        // all pieces, in rows
        List<List<PieceView>> rows = new ArrayList<>();
        List<PieceView> top = new ArrayList<>();
        double neck = sizes.neckOpening(size);
        if (shirt.getCollar() == CollarType.POLO) {
            top.add(new PieceView(null, rect(42 * unitsPerCm, 8 * unitsPerCm), null, "Collar", cm(42, 8, 1)));
            top.add(new PieceView(null, rect(4 * unitsPerCm, 16 * unitsPerCm), null, "Placket", cm(4, 16, 2)));
        } else if (shirt.getCollar() != CollarType.NONE) {
            Shape rib = rect(neck / 2 * unitsPerCm, 2.5 * unitsPerCm);
            top.add(new PieceView(null, rib, null, "Neck rib · front", cm(neck / 2, 2.5, 1)));
            top.add(new PieceView(null, rib, null, "Neck rib · back", cm(neck / 2, 2.5, 1)));
        }
        if (shirt.getPocket() != PocketOption.NONE) {
            Shape pocket = AffineTransform.getTranslateInstance(-100, -96).createTransformedShape(ShirtPainter.pocketShape(100));
            top.add(new PieceView(null, pocket, null, "Pocket", cm(13, 15, shirt.getPocket() == PocketOption.BOTH ? 2 : 1)));
        }
        top.add(new PieceView(PrintArea.LABEL, ShirtPainter.labelShape(), null, "Back – inside (label)", labelSize(size)));
        rows.add(top);
        // trim strips: click them to give the cuffs / the bottom hem strip their own colour
        List<PieceView> trims = new ArrayList<>();
        if (sleeves) {
            trims.add(new PieceView(null, rect(sizes.sleeveWidth(size) * unitsPerCm, 2.5 * unitsPerCm), null,
                    "Cuff", cm(sizes.sleeveWidth(size), 2.5, 2)));
        }
        trims.add(new PieceView(null, rect(sizes.frontWidth(size) * unitsPerCm, 3 * unitsPerCm), null,
                "Hem strip", cm(sizes.frontWidth(size), 3, 2)));
        rows.add(trims);
        if (sleeves) {
            rows.add(List.of(new PieceView(PrintArea.RIGHT_SLEEVE, sleeveShape, null, "Right sleeve", sleeveLabel),
                    new PieceView(PrintArea.LEFT_SLEEVE, sleeveShape, null, "Left sleeve", sleeveLabel)));
        }
        rows.add(List.of(new PieceView(PrintArea.FRONT, ShirtPainter.frontShape(shirt.getCollar()), null, "Front", bodyLabel),
                new PieceView(PrintArea.BACK, ShirtPainter.backShape(), null, "Back", bodyLabel)));

        double availW = boardW - RULER - 36;
        double gap = 18;
        double labelH = 38;
        double totalUnitsH = 0;
        for (List<PieceView> row : rows) {
            totalUnitsH += rowHeight(row);
        }
        double scaleW = (availW - gap) / (2 * PatternSizes.FRONT_WIDTH_UNITS);
        double scaleH = (boardH - 64 - rows.size() * labelH) / totalUnitsH;
        double scale = Math.min(scaleW, scaleH) * (0.86 + 0.14 * (sizes.frontWidth(size) / sizes.frontWidth(Size.XXL)));

        double contentH = totalUnitsH * scale + rows.size() * labelH;
        double y = Math.max(14, (boardH - 44 - contentH) / 2);
        g.setFont(Theme.BASE.deriveFont(Font.BOLD, 11.5f));
        FontMetrics fm = g.getFontMetrics();
        for (List<PieceView> row : rows) {
            double[] cellW = new double[row.size()];
            double rowW = gap * (row.size() - 1);
            for (int i = 0; i < row.size(); i++) {
                PieceView p = row.get(i);
                double labelW = Math.max(fm.stringWidth(p.name()), fm.stringWidth(p.label()) * 0.92);
                cellW[i] = Math.max(p.shape().getBounds2D().getWidth() * scale, labelW + 6);
                rowW += cellW[i];
            }
            double x = RULER + 18 + Math.max(0, (availW - rowW) / 2);
            double rowH = rowHeight(row) * scale;
            for (int i = 0; i < row.size(); i++) {
                PieceView p = row.get(i);
                Rectangle2D b = p.shape().getBounds2D();
                AffineTransform t = new AffineTransform();
                t.translate(x + (cellW[i] - b.getWidth() * scale) / 2, y + (rowH - b.getHeight() * scale));
                t.scale(scale, scale);
                t.translate(-b.getX(), -b.getY());
                views.add(new PieceView(p.area(), p.shape(), t, p.name(), p.label()));
                x += cellW[i] + gap;
            }
            y += rowH + labelH;
        }
    }

    private static double rowHeight(List<PieceView> row) {
        double h = 0;
        for (PieceView p : row) {
            h = Math.max(h, p.shape().getBounds2D().getHeight());
        }
        return h;
    }

    private static Shape rect(double w, double h) {
        return new Rectangle2D.Double(0, 0, w, h);
    }

    private static String cm(double w, double h, int cut) {
        return String.format("%.0f × %.0f cm · cut %d", w, h, cut);
    }
}
