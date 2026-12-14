package com.clothcraft.ui;

import com.clothcraft.command.ChangeStickerInkCommand;
import com.clothcraft.command.RemoveStickerCommand;
import com.clothcraft.command.ReorderStickerCommand;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import com.clothcraft.service.PatternSizes;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * The "Layers" tab: every print on the shirt (top layer first) with a thumbnail, the
 * piece it is on and its printed size in cm. The tools below change the ink color,
 * remove the background of an uploaded image, change the order or delete a layer.
 */
public class LayersPanel extends JPanel {

    private static final int[] INKS = {0xFFFFFF, 0x1E1E1E, 0x8B5CF6, 0xEC4899, 0xC62828, 0xD4A93C, 0x5B8C74};

    private final DesignController controller;
    private final SelectionModel selection;
    private final ImageUploader uploader;
    private final PatternSizes sizes = new PatternSizes();
    private final DefaultListModel<Sticker> listModel = new DefaultListModel<>();
    private final JList<Sticker> list = new JList<>(listModel);
    private final JLabel empty = Theme.muted("<html>No prints yet.<br>Use the Add tab, or drop an image on a pattern piece.</html>");
    private final FlatButton up = tool("Forward", Icons.Kind.UP);
    private final FlatButton down = tool("Backward", Icons.Kind.DOWN);
    private final FlatButton ink = tool("Ink color", null);
    private final FlatButton removeBg = tool("Background", Icons.Kind.IMAGE);
    private final FlatButton delete = tool("Delete", Icons.Kind.TRASH);
    private boolean adjusting;

    private final FlatButton oneInk = tool("One colour", null);
    private final FlatButton vectorBtn = tool("To vector", null);
    private final PrintActions actions;
    private final FlatButton rotL = iconTool(Icons.Kind.ROTATE_LEFT, "Rotate 15° left (Ctrl+Shift+R)");
    private final FlatButton rotR = iconTool(Icons.Kind.ROTATE_RIGHT, "Rotate 15° right (Ctrl+R)");
    private final FlatButton mirror = iconTool(Icons.Kind.MIRROR, "Mirror left-right (Ctrl+M)");
    private final FlatButton flipV = iconTool(Icons.Kind.FLIP_V, "Flip upside down");
    private final FlatButton centre = iconTool(Icons.Kind.CENTRE, "Centre on the piece (Ctrl+E)");
    private final FlatButton fit = iconTool(Icons.Kind.FIT, "Fit to the print area (Ctrl+Shift+F)");
    private final javax.swing.JSlider rotation = new javax.swing.JSlider(-180, 180, 0);
    private final JLabel rotationValue = Theme.muted("0°");
    private final JPanel arrange = new JPanel();
    private final JPanel textEffects = new JPanel(new GridLayout(1, 2, 6, 0));
    private final FlatButton arch = tool("Arch", null);
    private final FlatButton outline = tool("Outline", null);
    private final JLabel quality = new JLabel();
    private final javax.swing.JSpinner widthCm = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(10.0, 1.0, 80.0, 0.5));
    private final javax.swing.JSpinner heightCm = new javax.swing.JSpinner(new javax.swing.SpinnerNumberModel(10.0, 1.0, 80.0, 0.5));
    private final javax.swing.JSlider opacity = new javax.swing.JSlider(5, 100, 100);
    private final JLabel opacityValue = Theme.muted("100 %");
    private final javax.swing.JCheckBox wrap = new javax.swing.JCheckBox("Wrap over the side seams");
    private final javax.swing.JCheckBox keepProportions = new javax.swing.JCheckBox("Keep proportions");
    private final java.util.Map<String, FlatButton> presets = new java.util.LinkedHashMap<>();
    private Integer dragStartOpacity;
    /** Rotation of the print when the slider drag started (null = not dragging). */
    private Double dragStartRotation;
    private final FlatButton ideas = tool("Ideas", Icons.Kind.SPARKLE);

    public LayersPanel(DesignController controller, SelectionModel selection, ImageUploader uploader, PrintActions actions) {
        this.controller = controller;
        this.selection = selection;
        this.uploader = uploader;
        this.actions = actions;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        add(left(Theme.caption("Layers")));
        add(Box.createVerticalStrut(8));

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new LayerRenderer());
        list.setOpaque(false);
        list.setBackground(new Color(0, 0, 0, 0));
        list.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));
        list.addListSelectionListener(e -> {
            if (!adjusting && !e.getValueIsAdjusting()) {
                selection.setSelected(list.getSelectedValue());
            }
        });
        add(left(list));
        add(left(empty));
        add(Box.createVerticalStrut(12));

        JPanel tools = new JPanel(new GridLayout(0, 2, 6, 6));
        tools.setOpaque(false);
        tools.add(ink);
        tools.add(oneInk);
        tools.add(up);
        tools.add(down);
        tools.add(ideas);
        tools.add(delete);
        tools.setMaximumSize(new Dimension(Integer.MAX_VALUE, 124));
        add(left(tools));
        add(Box.createVerticalStrut(6));
        JPanel bgRow = new JPanel(new GridLayout(1, 2, 6, 0));
        bgRow.setOpaque(false);
        bgRow.add(removeBg);
        bgRow.add(vectorBtn);
        bgRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        add(left(bgRow));
        add(Box.createVerticalStrut(14));
        buildArrange();
        add(left(arrange));

        up.addActionListener(e -> move(+1));
        down.addActionListener(e -> move(-1));
        delete.addActionListener(e -> {
            Sticker s = selection.getSelected();
            if (s != null) {
                selection.setSelected(null);
                controller.execute(new RemoveStickerCommand(controller.getModel(), s));
            }
        });
        ink.addActionListener(e -> showInkMenu());
        oneInk.setToolTipText("Turn an uploaded picture into one colour that you can change");
        oneInk.addActionListener(e -> actions.makeOneInk());
        ideas.setToolTipText("Automatic design ideas for this print (Ctrl+I)");
        ideas.addActionListener(e -> actions.designIdeas());
        removeBg.setToolTipText("Remove the background of the image");
        vectorBtn.setToolTipText("Convert the image into sharp vector outlines (no blur at any size)");
        vectorBtn.addActionListener(e -> actions.vectorize());
        removeBg.addActionListener(e -> {
            Sticker s = selection.getSelected();
            if (s != null) {
                uploader.editExisting(s);
            }
        });

        controller.getModel().addListener(this::rebuild);
        selection.addListener(s -> syncSelection());
        rebuild(controller.getModel().getShirt());
    }

    /** Rotate / mirror / centre / fit buttons, the rotation slider, text effects and print quality. */
    private void buildArrange() {
        arrange.setOpaque(false);
        arrange.setLayout(new BoxLayout(arrange, BoxLayout.Y_AXIS));
        arrange.add(left(Theme.caption("Arrange")));
        arrange.add(Box.createVerticalStrut(8));
        JPanel row = new JPanel(new GridLayout(1, 6, 4, 0));
        row.setOpaque(false);
        for (FlatButton b : new FlatButton[]{rotL, rotR, mirror, flipV, centre, fit}) {
            row.add(b);
        }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        arrange.add(left(row));
        arrange.add(Box.createVerticalStrut(8));

        JPanel rotRow = new JPanel(new BorderLayout(8, 0));
        rotRow.setOpaque(false);
        JLabel rl = new JLabel("Rotation");
        rl.setForeground(Theme.DARK_TEXT);
        rl.setFont(Theme.SMALL);
        rotation.setOpaque(false);
        rotationValue.setPreferredSize(new Dimension(40, 20));
        rotRow.add(rl, BorderLayout.WEST);
        rotRow.add(rotation, BorderLayout.CENTER);
        rotRow.add(rotationValue, BorderLayout.EAST);
        rotRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        arrange.add(left(rotRow));
        arrange.add(Box.createVerticalStrut(8));

        // exact size in cm (the print keeps its proportions), opacity, seam wrapping
        JPanel sizeRow = new JPanel(new GridLayout(1, 4, 6, 0));
        sizeRow.setOpaque(false);
        sizeRow.add(small("W (cm)"));
        sizeRow.add(widthCm);
        sizeRow.add(small("H (cm)"));
        sizeRow.add(heightCm);
        sizeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        arrange.add(left(sizeRow));
        keepProportions.setOpaque(false);
        keepProportions.setForeground(Theme.TEXT);
        keepProportions.setFont(Theme.SMALL);
        keepProportions.setSelected(true);
        keepProportions.setToolTipText("Off: change width and height separately (stretch). The side handles on the print stretch too.");
        arrange.add(left(keepProportions));
        arrange.add(Box.createVerticalStrut(6));
        JPanel opRow = new JPanel(new BorderLayout(8, 0));
        opRow.setOpaque(false);
        JLabel ol = small("Opacity");
        ol.setPreferredSize(new Dimension(52, 20));
        opacity.setOpaque(false);
        opacityValue.setPreferredSize(new Dimension(40, 20));
        opRow.add(ol, BorderLayout.WEST);
        opRow.add(opacity, BorderLayout.CENTER);
        opRow.add(opacityValue, BorderLayout.EAST);
        opRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        arrange.add(left(opRow));
        wrap.setOpaque(false);
        wrap.setForeground(Theme.TEXT);
        wrap.setFont(Theme.SMALL);
        wrap.setToolTipText("Let a front / back print continue round the side of the shirt");
        arrange.add(left(wrap));
        arrange.add(Box.createVerticalStrut(8));

        arrange.add(left(Theme.caption("Quick placement")));
        arrange.add(Box.createVerticalStrut(6));
        JPanel placeGrid = new JPanel(new GridLayout(0, 3, 4, 4));
        placeGrid.setOpaque(false);
        for (String name : new String[]{"Chest", "Left chest", "Back", "Left sleeve", "Right sleeve", "Label"}) {
            FlatButton b = tool(name, null);
            b.setBorder(BorderFactory.createEmptyBorder(6, 3, 6, 3));
            b.addActionListener(e -> place(name));
            presets.put(name, b);
            placeGrid.add(b);
        }
        placeGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        arrange.add(left(placeGrid));
        arrange.add(Box.createVerticalStrut(8));

        widthCm.addChangeListener(e -> sizeTyped(true));
        heightCm.addChangeListener(e -> sizeTyped(false));
        opacity.addChangeListener(e -> opacityMoved());
        wrap.addActionListener(e -> {
            Sticker s = selection.getSelected();
            if (s != null && s.isWrapAllowed() != wrap.isSelected()) {
                boolean on = wrap.isSelected();
                controller.execute(new com.clothcraft.command.EditStickerCommand(controller.getModel(), s,
                        on ? "Wrap over seams" : "Stop at seams", p -> {
                            p.setWrapAllowed(on);
                            p.setPosition(p.getX(), p.getY());
                        }));
            }
        });

        textEffects.setOpaque(false);
        textEffects.add(arch);
        textEffects.add(outline);
        textEffects.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        arrange.add(left(textEffects));
        arrange.add(Box.createVerticalStrut(8));
        quality.setFont(Theme.SMALL);
        arrange.add(left(quality));

        rotL.addActionListener(e -> actions.rotate(-15));
        rotR.addActionListener(e -> actions.rotate(15));
        mirror.addActionListener(e -> actions.mirror());
        flipV.addActionListener(e -> actions.flipVertical());
        centre.addActionListener(e -> actions.centre());
        fit.addActionListener(e -> actions.fit());
        arch.setToolTipText("Bend the text into an arch, like college shirts");
        arch.addActionListener(e -> actions.toggleArch());
        outline.setToolTipText("An outline around the letters, like names on sports jerseys");
        outline.addActionListener(e -> showOutlineMenu());
        rotation.addChangeListener(e -> rotationMoved());
    }

    private static JLabel small(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.DARK_TEXT);
        l.setFont(Theme.SMALL);
        return l;
    }

    /** Width of the print at scale 1 in cm, and its height / width. */
    private double[] printMetrics(Sticker s) {
        double cmPerUnit = sizes.cmPerUnit(controller.getModel().getShirt().getSize());
        java.awt.image.BufferedImage img = StickerImages.baseImage(s);
        double aspect = img == null || img.getWidth() == 0 ? 1 : (double) img.getHeight() / img.getWidth();
        return new double[]{Sticker.BASE_WIDTH * cmPerUnit, aspect};
    }

    /** A width or height was typed: the print is scaled, keeping its proportions. */
    private void sizeTyped(boolean width) {
        Sticker s = selection.getSelected();
        if (adjusting || s == null) {
            return;
        }
        double[] m = printMetrics(s);
        double value = ((Number) (width ? widthCm : heightCm).getValue()).doubleValue();
        double stretch = s.getStretch();
        if (keepProportions.isSelected()) {
            double scale = width ? value / m[0] : value / (m[0] * m[1] * stretch);
            if (Math.abs(scale - s.getScale()) > 1e-3) {
                controller.execute(new com.clothcraft.command.ResizeStickerCommand(controller.getModel(), s, scale));
            }
        } else if (width) {
            // new width, same height
            double height = m[0] * m[1] * s.getScale() * stretch;
            double scale = value / m[0];
            controller.execute(com.clothcraft.command.EditStickerCommand.stretch(controller.getModel(), s, scale,
                    height / (m[0] * m[1] * scale)));
        } else {
            controller.execute(com.clothcraft.command.EditStickerCommand.stretch(controller.getModel(), s, s.getScale(),
                    value / (m[0] * m[1] * s.getScale())));
        }
    }

    /** Live opacity while dragging; one undo step when the slider is let go. */
    private void opacityMoved() {
        Sticker s = selection.getSelected();
        opacityValue.setText(opacity.getValue() + " %");
        if (adjusting || s == null) {
            return;
        }
        if (opacity.getValueIsAdjusting()) {
            if (dragStartOpacity == null) {
                dragStartOpacity = s.getOpacity();
            }
            s.setOpacity(opacity.getValue());
            controller.getModel().fireDesignChanged();
        } else {
            if (dragStartOpacity != null) {
                s.setOpacity(dragStartOpacity);
                dragStartOpacity = null;
            }
            int v = opacity.getValue();
            if (s.getOpacity() != v) {
                controller.execute(new com.clothcraft.command.EditStickerCommand(controller.getModel(), s, "Opacity",
                        p -> p.setOpacity(v)));
            }
        }
    }

    /** Quick placement presets, like in print-on-demand editors. */
    private void place(String name) {
        Sticker s = selection.getSelected();
        if (s == null) {
            return;
        }
        com.clothcraft.model.PrintArea area;
        double x, y, scale;
        switch (name) {
            case "Chest" -> { area = com.clothcraft.model.PrintArea.FRONT; x = 150; y = 140; scale = 1.1; }
            case "Left chest" -> { area = com.clothcraft.model.PrintArea.FRONT; x = 174; y = 112; scale = 0.45; }
            case "Back" -> { area = com.clothcraft.model.PrintArea.BACK; x = 150; y = 125; scale = 1.5; }
            case "Left sleeve" -> { area = com.clothcraft.model.PrintArea.LEFT_SLEEVE; x = 56; y = 30; scale = 0.6; }
            case "Right sleeve" -> { area = com.clothcraft.model.PrintArea.RIGHT_SLEEVE; x = 56; y = 30; scale = 0.6; }
            default -> { area = com.clothcraft.model.PrintArea.LABEL; x = 150; y = 50; scale = 0.45; }
        }
        if (s instanceof TextSticker) {
            scale *= 0.9;
        }
        if (controller.execute(com.clothcraft.command.EditStickerCommand.place(controller.getModel(), s, name, area, x, y, scale))) {
            selection.setActiveArea(area);
        }
    }

    /** Live rotation while dragging; one undo step when the slider is let go. */
    private void rotationMoved() {
        Sticker s = selection.getSelected();
        rotationValue.setText(rotation.getValue() + "°");
        if (adjusting || s == null) {
            return;
        }
        if (rotation.getValueIsAdjusting()) {
            if (dragStartRotation == null) {
                dragStartRotation = s.getRotation();
            }
            s.setRotation(rotation.getValue());
            controller.getModel().fireDesignChanged();
        } else {
            if (dragStartRotation != null) {
                s.setRotation(dragStartRotation);
                dragStartRotation = null;
            }
            if (Math.round(s.getRotation()) != rotation.getValue()) {
                actions.setRotation(rotation.getValue());
            }
        }
    }

    private void showOutlineMenu() {
        if (!(selection.getSelected() instanceof TextSticker t)) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JPanel swatches = new JPanel(new GridLayout(1, 0, 2, 0));
        swatches.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        FlatButton none = new FlatButton("None", FlatButton.Style.GHOST);
        none.setFont(Theme.SMALL);
        none.addActionListener(e -> {
            menu.setVisible(false);
            actions.setTextOutline(null);
        });
        swatches.add(none);
        for (int rgb : INKS) {
            SwatchButton b = new SwatchButton(new Color(rgb), String.format("Outline #%06X", rgb));
            b.setSelectedSwatch(t.getOutlineRgb() != null && t.getOutlineRgb() == rgb);
            b.addActionListener(e -> {
                menu.setVisible(false);
                actions.setTextOutline(rgb);
            });
            swatches.add(b);
        }
        menu.add(swatches);
        menu.show(outline, 0, outline.getHeight());
    }

    private static FlatButton iconTool(Icons.Kind icon, String tip) {
        FlatButton b = new FlatButton("", Icons.of(icon, 17, Theme.TEXT), FlatButton.Style.GHOST);
        b.setToolTipText(tip);
        b.setMargin(new java.awt.Insets(6, 4, 6, 4));
        return b;
    }

    private static FlatButton tool(String text, Icons.Kind icon) {
        FlatButton b = new FlatButton(text, icon == null ? null : Icons.of(icon, 15, Theme.TEXT), FlatButton.Style.GHOST);
        b.setFont(Theme.SMALL.deriveFont(java.awt.Font.BOLD));
        b.setMargin(new java.awt.Insets(6, 8, 6, 8));
        return b;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private void rebuild(Shirt shirt) {
        adjusting = true;
        listModel.clear();
        List<Sticker> stickers = shirt.getStickers();
        for (int i = stickers.size() - 1; i >= 0; i--) {
            listModel.addElement(stickers.get(i));
        }
        adjusting = false;
        empty.setVisible(stickers.isEmpty());
        syncSelection();
        revalidate();
        repaint();
    }

    private void syncSelection() {
        adjusting = true;
        Sticker s = selection.getSelected();
        if (s == null) {
            list.clearSelection();
        } else {
            list.setSelectedValue(s, true);
        }
        adjusting = false;
        Sticker sel = selection.getSelected();
        List<Sticker> stickers = controller.getModel().getShirt().getStickers();
        int index = sel == null ? -1 : stickers.indexOf(sel);
        up.setEnabled(index >= 0 && index < stickers.size() - 1);
        down.setEnabled(index > 0);
        delete.setEnabled(index >= 0);
        ink.setEnabled(index >= 0 && sel.getTintRgb() != null);
        removeBg.setEnabled(index >= 0 && sel.getTintRgb() == null && !(sel instanceof TextSticker));
        oneInk.setEnabled(index >= 0 && sel.getTintRgb() == null && !(sel instanceof TextSticker)
                && !ImageLoader.isVector(sel.getImagePath()));
        vectorBtn.setEnabled(index >= 0 && !(sel instanceof TextSticker) && !ImageLoader.isVector(sel.getImagePath()));
        ideas.setEnabled(index >= 0);
        boolean has = index >= 0;
        for (FlatButton b : new FlatButton[]{rotL, rotR, mirror, flipV, centre, fit}) {
            b.setEnabled(has);
        }
        rotation.setEnabled(has);
        if (dragStartRotation == null) {
            adjusting = true;
            rotation.setValue(has ? (int) Math.round(sel.getRotation()) : 0);
            rotationValue.setText(rotation.getValue() + "°");
            adjusting = false;
        }
        textEffects.setVisible(has && sel instanceof TextSticker);
        widthCm.setEnabled(has);
        heightCm.setEnabled(has);
        opacity.setEnabled(has);
        wrap.setVisible(has && sel.getArea().isBody());
        boolean sleeves = controller.getModel().getShirt().getSleeves() != com.clothcraft.model.SleeveType.SLEEVELESS;
        for (java.util.Map.Entry<String, FlatButton> e : presets.entrySet()) {
            e.getValue().setEnabled(has && (sleeves || !e.getKey().endsWith("sleeve")));
        }
        if (has) {
            adjusting = true;
            double[] m = printMetrics(sel);
            widthCm.setValue(Math.round(m[0] * sel.getScale() * 10) / 10.0);
            heightCm.setValue(Math.round(m[0] * m[1] * sel.getScale() * sel.getStretch() * 10) / 10.0);
            if (dragStartOpacity == null) {
                opacity.setValue(sel.getOpacity());
                opacityValue.setText(sel.getOpacity() + " %");
            }
            wrap.setSelected(sel.isWrapAllowed());
            adjusting = false;
        }
        if (has && sel instanceof TextSticker t) {
            arch.setText(t.isArched() ? "Straight" : "Arch");
            outline.setText(t.getOutlineRgb() == null ? "Outline" : "Outline: on");
        }
        QualityCheck.Result q = has ? QualityCheck.of(sel, controller.getModel().getShirt().getSize()) : null;
        quality.setVisible(q != null);
        if (q != null) {
            String hint = q.grade() == com.clothcraft.service.PrintQuality.Grade.LOW
                    ? "<br>Make it smaller or use a bigger image." : "";
            quality.setText(q.vector()
                    ? String.format("<html>Print quality: <b><font color='#%06X'>Vector</font></b> · sharp at any size</html>",
                    q.grade().getRgb())
                    : String.format("<html>Print quality: <b><font color='#%06X'>%s</font></b> · %d dpi%s</html>",
                    q.grade().getRgb(), q.grade().getLabel(), Math.round(q.dpi()), hint));
            quality.setForeground(Theme.DARK_TEXT);
        }
    }

    private void move(int delta) {
        Sticker s = selection.getSelected();
        if (s != null) {
            int index = controller.getModel().getShirt().getStickers().indexOf(s);
            controller.execute(new ReorderStickerCommand(controller.getModel(), s, index + delta));
        }
    }

    private void showInkMenu() {
        Sticker s = selection.getSelected();
        if (s == null) {
            return;
        }
        JPopupMenu menu = new JPopupMenu();
        JPanel swatches = new JPanel(new GridLayout(1, 0, 2, 0));
        swatches.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        for (int rgb : INKS) {
            SwatchButton b = new SwatchButton(new Color(rgb), String.format("#%06X", rgb));
            b.setSelectedSwatch(s.getTintRgb() != null && s.getTintRgb() == rgb);
            b.addActionListener(e -> {
                menu.setVisible(false);
                controller.execute(new ChangeStickerInkCommand(controller.getModel(), s, rgb));
            });
            swatches.add(b);
        }
        SwatchButton custom = new SwatchButton(null, "Custom...");
        custom.addActionListener(e -> {
            menu.setVisible(false);
            Color c = JColorChooser.showDialog(this, "Ink color", new Color(s.getTintRgb()));
            if (c != null) {
                controller.execute(new ChangeStickerInkCommand(controller.getModel(), s, c.getRGB()));
            }
        });
        swatches.add(custom);
        menu.add(swatches);
        menu.show(ink, 0, ink.getHeight());
    }

    /** One row: thumbnail, name, piece and printed size. */
    private class LayerRenderer extends JPanel implements ListCellRenderer<Sticker> {
        private final JLabel thumb = new JLabel();
        private final JLabel name = new JLabel();
        private final JLabel detail = Theme.muted("");
        private boolean selectedRow;

        LayerRenderer() {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(5, 6, 5, 6));
            thumb.setPreferredSize(new Dimension(36, 36));
            thumb.setHorizontalAlignment(JLabel.CENTER);
            name.setFont(Theme.BOLD);
            name.setForeground(Theme.TEXT);
            JPanel text = new JPanel(new GridLayout(2, 1));
            text.setOpaque(false);
            text.add(name);
            text.add(detail);
            add(thumb, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Sticker> l, Sticker s, int index,
                                                      boolean isSelected, boolean focus) {
            selectedRow = isSelected;
            BufferedImage img = StickerImages.imageFor(s);
            if (img != null) {
                int box = 28;
                double r = Math.min((double) box / img.getWidth(), (double) box / img.getHeight());
                thumb.setIcon(new ImageIcon(img.getScaledInstance(Math.max(1, (int) (img.getWidth() * r)),
                        Math.max(1, (int) (img.getHeight() * r)), Image.SCALE_FAST)));
            } else {
                thumb.setIcon(null);
            }
            String n = s.getDisplayName();
            name.setText(n.length() > 22 ? n.substring(0, 21) + "…" : n);
            Rectangle2D b = ShirtPainter.stickerBounds(s);
            String kind = s instanceof TextSticker ? "text" : s.getTintRgb() != null ? "graphic" : "image";
            var size = controller.getModel().getShirt().getSize();
            detail.setText(String.format("%s · %s · %d × %d cm", kind, s.getArea().getDisplayName().toLowerCase(),
                    sizes.toCm(b.getWidth(), size), sizes.toCm(b.getHeight(), size)));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (selectedRow) {
                g.setColor(Theme.ACCENT_LIGHT);
                g.fill(new RoundRectangle2D.Double(0, 1, getWidth(), getHeight() - 2, 10, 10));
            }
            g.setColor(Theme.DARK_PANEL);
            g.fill(new RoundRectangle2D.Double(6, (getHeight() - 36) / 2.0, 36, 36, 8, 8));
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
