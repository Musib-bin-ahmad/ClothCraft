package com.clothcraft.ui;

import com.clothcraft.command.MoveStickerCommand;
import com.clothcraft.command.ResizeStickerCommand;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * The 3D view of the shirt. It shows the picture made by {@link ShirtRenderer3D} and is
 * fully interactive:
 * <ul>
 *     <li>drag the shirt to turn it (it keeps turning a little after you let go);</li>
 *     <li>click a print on the shirt to select it and drag it to move it across the fabric;</li>
 *     <li>mouse wheel over a print resizes it, elsewhere it zooms; double-click resets the view;</li>
 *     <li>buttons for Front / Back / Left / Right and auto-rotate.</li>
 * </ul>
 * While the shirt moves it is rendered at normal resolution; when it stops it is rendered
 * once more at double resolution, which gives smooth edges.
 */
public class ShirtCanvas extends JPanel {

    private static final double DEFAULT_YAW = -24;
    private static final double DEFAULT_PITCH = 6;

    private final DesignModel model;
    private final DesignController controller; // null for small read-only previews
    private final SelectionModel selection;    // null for small read-only previews
    private final ShirtRenderer3D renderer = new ShirtRenderer3D();

    private double yaw = DEFAULT_YAW;
    private double pitch = DEFAULT_PITCH;
    private double zoom = 1;
    /** Where the camera is turning to (pitch / zoom), used by the view buttons. */
    private double targetPitch = DEFAULT_PITCH;
    private double targetZoom = Double.NaN;
    private boolean cameraMove;
    private double neckFocus;
    private Color studioBackdrop;
    private double targetFocus;
    private FlatButton fullButton;
    private Runnable onFullView = () -> { };
    private Runnable onAutoRotateChanged = () -> { };
    private double targetYaw = Double.NaN;
    private double velocity;
    private boolean autoRotate;
    private boolean texturesDirty = true;
    private boolean highQuality = true;
    private ShirtRenderer3D.Frame frame;
    private int frameW, frameH;
    private boolean frameValid;
    private boolean turnLocked; // do not turn the shirt while the user works on it in 3D

    // mouse state
    private enum Drag { NONE, ROTATE, PRINT }
    private Drag drag = Drag.NONE;
    private Sticker dragged;
    private double startX, startY, grabDx, grabDy;
    private PrintArea startArea;
    private boolean moved;

    private final Timer animation = new Timer(16, e -> tick());
    private final Timer settle = new Timer(170, e -> {
        highQuality = true;
        frameValid = false;
        repaint();
    });
    private final Timer liveUpdate = new Timer(40, e -> {
        texturesDirty = true;
        invalidateFrame(true);
    });

    private FlatButton autoButton;
    private Runnable onLiveChange = () -> { };
    private PrintActions actions;

    /** Copy / paste / delete / right-click menu on the 3D shirt. */
    public void setActions(PrintActions actions) {
        this.actions = actions;
        setFocusable(true);
        getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke("DELETE"), "deletePrint");
        getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke("BACK_SPACE"), "deletePrint");
        getActionMap().put("deletePrint", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                actions.delete();
            }
        });
    }

    /** Called while a print is dragged on the 3D shirt, so the editor can follow live. */
    public void setOnLiveChange(Runnable onLiveChange) {
        this.onLiveChange = onLiveChange;
    }

    /** The big interactive 3D view of the main window. */
    public ShirtCanvas(DesignController controller, SelectionModel selection) {
        this(controller.getModel(), controller, selection);
        selection.addAreaListener(area -> {
            if (!turnLocked) {
                showArea(area);
            }
        });
        selection.addListener(s -> refresh()); // the selected print is outlined on the shirt
    }

    /** A small 3D preview (cart, history, compare). It can still be turned by dragging. */
    public ShirtCanvas(DesignModel model) {
        this(model, null, null);
    }

    private ShirtCanvas(DesignModel model, DesignController controller, SelectionModel selection) {
        this.model = model;
        this.controller = controller;
        this.selection = selection;
        settle.setRepeats(false);
        liveUpdate.setRepeats(false);
        setPreferredSize(new Dimension(controller != null ? 520 : 240, controller != null ? 640 : 300));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        model.addListener(shirt -> refresh());
        installMouse();
        if (controller != null) {
            buildOverlay();
        }
    }

    /** The design changed (or a print is being dragged in the editor): update the textures soon. */
    public void refresh() {
        if (!liveUpdate.isRunning()) {
            liveUpdate.start();
        }
    }

    /** Turns the shirt so that the given print area faces the viewer. */
    public void showArea(PrintArea area) {
        double target = switch (area) {
            case FRONT -> DEFAULT_YAW;
            case BACK -> 180 + 20;
            case LEFT_SLEEVE -> -68;
            case LABEL -> 0;
            case RIGHT_SLEEVE -> 68;
        };
        turnTo(target);
        // the inside label is seen by looking down into the collar
        targetPitch = area == PrintArea.LABEL ? 24 : DEFAULT_PITCH;
        targetZoom = area == PrintArea.LABEL ? 2.6 : (zoom > 1.5 ? 1 : Double.NaN);
        targetFocus = area == PrintArea.LABEL ? 1 : 0;
        cameraMove = true;
        startAnimation();
    }

    public void turnTo(double degrees) {
        autoRotate = false;
        updateAutoButton();
        velocity = 0;
        targetYaw = degrees;
        startAnimation();
    }

    // ------------------------------------------------------------------ painting

    private int bottomSpace() {
        return controller != null ? 56 : 0;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (texturesDirty) {
            renderer.update(model.getShirt(), selection == null ? null : selection.getSelected());
            texturesDirty = false;
            frameValid = false;
        }
        int q = highQuality ? 2 : 1;
        int viewH = Math.max(1, h - bottomSpace());
        if (!frameValid || frame == null || frameW != w * q || frameH != viewH * q) {
            frameW = w * q;
            frameH = viewH * q;
            renderer.setNeckFocus(neckFocus);
            frame = renderer.render(frameW, frameH, yaw, pitch, zoom);
            frameValid = true;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        if (bottomSpace() > 0) {
            ShirtPainter.paintStudioBackground(g, w, h, studioBackdrop);
        }
        g.drawImage(frame.image, 0, 0, w, viewH, null);
        g.dispose();
    }

    private void invalidateFrame(boolean moving) {
        frameValid = false;
        if (moving) {
            highQuality = false;
            settle.restart();
        }
        repaint();
    }

    /** What is under the mouse in the last picture. */
    private ShirtRenderer3D.Pick pickAt(int x, int y) {
        if (frame == null || getWidth() == 0) {
            return null;
        }
        int viewH = Math.max(1, getHeight() - bottomSpace());
        int fx = (int) ((double) x / getWidth() * frameW);
        int fy = (int) ((double) y / viewH * frameH);
        return frame.pick(fx, fy);
    }

    private Sticker printAt(ShirtRenderer3D.Pick pick) {
        if (pick == null) {
            return null;
        }
        List<Sticker> list = model.getShirt().getStickers(pick.area());
        for (int i = list.size() - 1; i >= 0; i--) {
            if (ShirtPainter.stickerBounds(list.get(i)).contains(pick.x(), pick.y())) {
                return list.get(i);
            }
        }
        // the part of a front / back print that wraps round the side seam onto this piece
        if (pick.area().isBody()) {
            double ox = com.clothcraft.model.SideSeam.toOtherPiece(pick.x(), pick.y());
            List<Sticker> other = model.getShirt().getStickers(pick.area().opposite());
            for (int i = other.size() - 1; i >= 0; i--) {
                if (ShirtPainter.stickerBounds(other.get(i)).contains(ox, pick.y())) {
                    return other.get(i);
                }
            }
        }
        return null;
    }

    /** The picked point in the coordinates of the print's own piece (it may be on the other body piece). */
    private static double localX(ShirtRenderer3D.Pick pick, Sticker s) {
        if (pick.area() != s.getArea() && pick.area().isBody() && s.getArea().isBody()) {
            return com.clothcraft.model.SideSeam.toOtherPiece(pick.x(), pick.y());
        }
        return pick.x();
    }

    // ------------------------------------------------------------------ animation

    private void startAnimation() {
        if (!animation.isRunning()) {
            animation.start();
        }
    }

    private void tick() {
        boolean moving = false;
        if (!Double.isNaN(targetYaw)) {
            double diff = ((targetYaw - yaw) % 360 + 540) % 360 - 180; // shortest way round
            if (Math.abs(diff) < 0.4) {
                yaw = targetYaw;
                targetYaw = Double.NaN;
            } else {
                yaw += diff * 0.14;
                moving = true;
            }
        }
        if (cameraMove) {
            boolean done = Math.abs(targetPitch - pitch) < 0.3 && Math.abs(targetFocus - neckFocus) < 0.01
                    && (Double.isNaN(targetZoom) || Math.abs(targetZoom - zoom) < 0.01);
            pitch += (targetPitch - pitch) * 0.14;
            neckFocus += (targetFocus - neckFocus) * 0.14;
            if (!Double.isNaN(targetZoom)) {
                zoom += (targetZoom - zoom) * 0.14;
            }
            if (done && Double.isNaN(targetYaw)) {
                cameraMove = false;
                targetZoom = Double.NaN;
            } else {
                moving = true;
            }
        }
        if (!moving && autoRotate && drag == Drag.NONE) {
            yaw += 0.6;
            moving = true;
        } else if (!moving && drag == Drag.NONE && Math.abs(velocity) > 0.05) {
            yaw += velocity;
            velocity *= 0.93;
            moving = true;
        }
        if (moving) {
            invalidateFrame(true);
        } else if (drag == Drag.NONE) {
            animation.stop();
        }
    }

    // ------------------------------------------------------------------ mouse

    private void installMouse() {
        MouseAdapter mouse = new MouseAdapter() {
            private int lastX, lastY;

            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                lastX = e.getX();
                lastY = e.getY();
                if (javax.swing.SwingUtilities.isRightMouseButton(e) && actions != null) {
                    ShirtRenderer3D.Pick pick = pickAt(e.getX(), e.getY());
                    Sticker target = printAt(pick);
                    turnLocked = true;
                    if (pick != null) {
                        selection.setActiveArea(pick.area());
                    }
                    javax.swing.JPopupMenu menu = actions.menuFor(target);
                    turnLocked = false;
                    menu.show(ShirtCanvas.this, e.getX(), e.getY());
                    drag = Drag.NONE;
                    return;
                }
                targetYaw = Double.NaN;
                cameraMove = false;
                velocity = 0;
                drag = Drag.ROTATE;
                if (controller == null) {
                    return;
                }
                ShirtRenderer3D.Pick pick = pickAt(e.getX(), e.getY());
                if (pick == null) {
                    return;
                }
                turnLocked = true;
                selection.setActiveArea(pick.area());
                Sticker hit = printAt(pick);
                selection.setSelected(hit);
                turnLocked = false;
                if (hit != null) {
                    drag = Drag.PRINT;
                    dragged = hit;
                    startX = hit.getX();
                    startY = hit.getY();
                    startArea = hit.getArea();
                    turnLocked = true;
                    selection.setActiveArea(hit.getArea());
                    turnLocked = false;
                    grabDx = localX(pick, hit) - hit.getX();
                    grabDy = pick.y() - hit.getY();
                    moved = false;
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (drag == Drag.PRINT) {
                    ShirtRenderer3D.Pick pick = pickAt(e.getX(), e.getY());
                    boolean sameBody = pick != null && pick.area().isBody() && dragged.getArea().isBody();
                    if (pick != null && (pick.area() == dragged.getArea() || sameBody)) {
                        // a front / back print keeps going round the side seams onto the other piece
                        dragged.setPositionWrapping(localX(pick, dragged) - grabDx, pick.y() - grabDy);
                        moved = true;
                        texturesDirty = true;
                        invalidateFrame(true);
                        onLiveChange.run();
                    }
                    return;
                }
                if (drag != Drag.ROTATE) {
                    return;
                }
                int dx = e.getX() - lastX;
                int dy = e.getY() - lastY;
                lastX = e.getX();
                lastY = e.getY();
                yaw += dx * 0.55;
                pitch = Math.max(-25, Math.min(70, pitch + dy * 0.3));
                velocity = dx * 0.55;
                if (autoRotate) {
                    autoRotate = false;
                    updateAutoButton();
                }
                setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                invalidateFrame(true);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (drag == Drag.PRINT && moved) {
                    double toX = dragged.getX();
                    double toY = dragged.getY();
                    PrintArea toArea = dragged.getArea();
                    dragged.moveTo(startArea, startX, startY);
                    turnLocked = true;
                    controller.execute(new MoveStickerCommand(model, dragged, startArea, startX, startY, toArea, toX, toY));
                    if (toArea != startArea) {
                        selection.setActiveArea(toArea);
                    }
                    turnLocked = false;
                }
                drag = Drag.NONE;
                dragged = null;
                updateCursor(e.getX(), e.getY());
                startAnimation(); // let it spin on a little
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && actions != null
                        && printAt(pickAt(e.getX(), e.getY())) instanceof com.clothcraft.model.TextSticker t) {
                    actions.editText(t, e.getLocationOnScreen());
                    return;
                }
                if (e.getClickCount() == 2 && pickAt(e.getX(), e.getY()) == null) {
                    zoom = 1;
                    turnTo(DEFAULT_YAW);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                updateCursor(e.getX(), e.getY());
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                Sticker target = controller == null ? null : printAt(pickAt(e.getX(), e.getY()));
                if (target != null) {
                    turnLocked = true;
                    selection.setSelected(target);
                    double factor = e.getWheelRotation() < 0 ? 1.08 : 1 / 1.08;
                    double newScale = Math.max(Sticker.MIN_SCALE, Math.min(Sticker.MAX_SCALE, target.getScale() * factor));
                    controller.execute(new ResizeStickerCommand(model, target, newScale));
                    turnLocked = false;
                    return;
                }
                zoom = Math.max(0.7, Math.min(3.2, zoom * (e.getWheelRotation() < 0 ? 1.08 : 1 / 1.08)));
                invalidateFrame(true);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
    }

    private void updateCursor(int x, int y) {
        if (controller == null) {
            return;
        }
        ShirtRenderer3D.Pick pick = pickAt(x, y);
        if (printAt(pick) != null) {
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            setToolTipText("Drag to move the print · scroll to resize");
        } else if (pick != null) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(pick.area().getDisplayName() + " · click to print here, drag to turn");
        } else {
            setCursor(Cursor.getDefaultCursor());
            setToolTipText(null);
        }
    }

    // ------------------------------------------------------------------ toolbar

    private void buildOverlay() {
        setLayout(null);
        JLabel hint = new JLabel("3D  ·  drag to turn  ·  drag a print to move it  ·  scroll to zoom") {
            @Override
            protected void paintComponent(Graphics g) {
                pill(g, this, new Color(30, 35, 33, 170));
                super.paintComponent(g);
            }
        };
        hint.setForeground(new Color(0xE8ECEA));
        hint.setFont(Theme.SMALL);
        hint.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
        add(hint);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 4)) {
            @Override
            protected void paintComponent(Graphics g) {
                pill(g, this, new Color(30, 35, 33, 225));
            }
        };
        bar.setOpaque(false);
        bar.add(viewButton("Front", () -> showArea(PrintArea.FRONT)));
        bar.add(viewButton("Back", () -> showArea(PrintArea.BACK)));
        bar.add(viewButton("Left", () -> showArea(PrintArea.LEFT_SLEEVE)));
        bar.add(viewButton("Right", () -> showArea(PrintArea.RIGHT_SLEEVE)));
        FlatButton label = viewButton("Label", () -> showArea(PrintArea.LABEL));
        label.setToolTipText("Look into the collar at the inside neck label");
        bar.add(label);
        autoButton = new FlatButton("Auto", Icons.of(Icons.Kind.ROTATE_RIGHT, 14, Theme.TEXT), FlatButton.Style.DARK);
        autoButton.setToolTipText("Turntable: let the shirt turn slowly");
        autoButton.addActionListener(e -> setAutoRotate(!autoRotate));
        compact(autoButton);
        bar.add(autoButton);
        bar.add(viewButton("Reset", this::resetView));
        fullButton = new FlatButton("", Icons.of(Icons.Kind.FIT, 15, Theme.TEXT), FlatButton.Style.DARK);
        fullButton.setToolTipText("Full view: show only the 3D shirt (F11)");
        fullButton.addActionListener(e -> onFullView.run());
        compact(fullButton);
        bar.add(fullButton);
        add(bar);
    }

    /** Small toolbar buttons so all of them fit also in a narrow 3D view. */
    private static void compact(FlatButton b) {
        b.setFont(Theme.SMALL);
        b.setIconTextGap(3);
        b.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8)); // Nimbus borders are wide; keep the toolbar narrow
    }

    /** Turntable on / off. */
    public void setAutoRotate(boolean on) {
        autoRotate = on;
        targetYaw = Double.NaN;
        cameraMove = false;
        updateAutoButton();
        startAnimation();
    }

    public boolean isAutoRotate() {
        return autoRotate;
    }

    /** Front view, normal height and zoom. */
    /** The current turning angle (radians), e.g. to save a picture of what the user sees. */
    public double getYaw() {
        return yaw;
    }

    public void resetView() {
        targetZoom = 1;
        targetPitch = DEFAULT_PITCH;
        targetFocus = 0;
        cameraMove = true;
        turnTo(DEFAULT_YAW);
    }

    /** Studio settings from the Studio tab: light, sheen and backdrop. */
    public void setStudio(double lightAngle, double brightness, double sheen, Color backdrop) {
        renderer.setLighting(lightAngle, brightness, sheen);
        renderer.setBackdrop(backdrop);
        studioBackdrop = backdrop;
        invalidateFrame(false);
    }

    /** Called by the full-view button (the main window hides or shows the other panels). */
    public void setOnFullView(Runnable onFullView) {
        this.onFullView = onFullView == null ? () -> { } : onFullView;
    }

    /** Called when the turntable is switched on or off (also by dragging). */
    public void setOnAutoRotateChanged(Runnable r) {
        this.onAutoRotateChanged = r == null ? () -> { } : r;
    }

    /** Shows whether the full view is on. */
    public void setFullViewActive(boolean active) {
        if (fullButton != null) {
            fullButton.setActive(active);
            fullButton.setToolTipText(active ? "Back to the studio (F11 or Esc)" : "Full view: show only the 3D shirt (F11)");
        }
    }

    private FlatButton viewButton(String text, Runnable action) {
        FlatButton b = new FlatButton(text, FlatButton.Style.DARK);
        compact(b);
        b.addActionListener(e -> action.run());
        return b;
    }

    private void updateAutoButton() {
        if (autoButton != null) {
            autoButton.setActive(autoRotate);
        }
        onAutoRotateChanged.run();
    }

    private static void pill(Graphics g0, JComponent c, Color color) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fill(new RoundRectangle2D.Double(0, 0, c.getWidth(), c.getHeight(), c.getHeight(), c.getHeight()));
        g.dispose();
    }

    @Override
    public void doLayout() {
        if (getComponentCount() < 2) {
            return;
        }
        JComponent hint = (JComponent) getComponent(0);
        JComponent bar = (JComponent) getComponent(1);
        java.awt.Dimension hs = hint.getPreferredSize();
        hint.setBounds((getWidth() - hs.width) / 2, 12, hs.width, hs.height);
        java.awt.Dimension bs = bar.getPreferredSize();
        bar.setBounds((getWidth() - bs.width) / 2, getHeight() - bs.height - 10, bs.width, bs.height);
    }
}
