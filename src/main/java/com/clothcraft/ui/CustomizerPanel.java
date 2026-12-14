package com.clothcraft.ui;

import com.clothcraft.command.ChangeCollarCommand;
import com.clothcraft.command.ChangeBlockColorCommand;
import com.clothcraft.model.ColorZone;
import com.clothcraft.command.ChangeColorCommand;
import com.clothcraft.service.PriceCalculator;
import com.clothcraft.command.ChangeFabricCommand;
import com.clothcraft.command.ChangePocketCommand;
import com.clothcraft.command.ChangeSizeCommand;
import com.clothcraft.command.ChangeSleevesCommand;
import com.clothcraft.command.Command;
import com.clothcraft.fabric.Fabric;
import com.clothcraft.fabric.FabricRegistry;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The "Shirt" tab: sleeves and collar as picture cards, pocket, material (JComboBox),
 * colour swatches and size. Every change is an undoable command. The controls listen to
 * the model, so after undo / redo / open they show the current design; the
 * {@code updating} flag stops them from creating commands while they are being updated.
 */
public class CustomizerPanel extends JPanel {

    private static final int[] SWATCHES = {
            0xF4F1EA, 0xFFFFFF, 0x1C1C1C, 0x1F2A44, 0x5B7553, 0xA3262A, 0xC9B28B,
            0x9DB4C8, 0xE3A7B5, 0x6E6E6E, 0x5B8C74, 0xD9792B, 0x4B3A6B
    };
    private static final String[] SWATCH_NAMES = {
            "Natural", "White", "Black", "Navy", "Olive", "Deep red", "Sand",
            "Dusty blue", "Rose", "Charcoal", "Sage", "Burnt orange", "Plum"
    };

    private final DesignController controller;
    private final Map<SleeveType, OptionCard> sleeveCards = new EnumMap<>(SleeveType.class);
    private final Map<CollarType, OptionCard> collarCards = new EnumMap<>(CollarType.class);
    private final Map<PocketOption, JToggleButton> pocketButtons = new EnumMap<>(PocketOption.class);
    private final Map<Size, JToggleButton> sizeButtons = new EnumMap<>(Size.class);
    private final List<SwatchButton> swatches = new ArrayList<>();
    private final JComboBox<Fabric> fabricBox = new JComboBox<>(FabricRegistry.getAll().toArray(new Fabric[0]));
    private final JLabel colorValue = Theme.muted("");
    /** Colour blocking swatches per zone (sleeves, collar, cuffs, hem). */
    private final Map<ColorZone, List<SwatchButton>> blockSwatches =
            new EnumMap<>(ColorZone.class);
    private final Map<ColorZone, SwatchButton> sameButtons =
            new EnumMap<>(ColorZone.class);
    private final Map<ColorZone, JLabel> blockStates =
            new EnumMap<>(ColorZone.class);
    private static final int[] BLOCK_COLOURS = {0xFFFFFF, 0x1C1C1C, 0x1F2A44, 0xA3262A, 0x5B7553, 0xD9792B, 0x8B5CF6};
    private boolean updating;

    public CustomizerPanel(DesignController controller, Runnable openSizeRecommender) {
        this.controller = controller;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        // sleeves
        add(left(Theme.caption("Sleeves")));
        add(Box.createVerticalStrut(8));
        JPanel sleeveRow = new JPanel(new GridLayout(1, 3, 8, 0));
        sleeveRow.setOpaque(false);
        ButtonGroup sleeveGroup = new ButtonGroup();
        for (SleeveType t : SleeveType.values()) {
            OptionCard card = new OptionCard(t.getDisplayName(), t);
            card.addActionListener(e -> apply(new ChangeSleevesCommand(controller.getModel(), t)));
            sleeveGroup.add(card);
            sleeveCards.put(t, card);
            sleeveRow.add(card);
        }
        sleeveRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        add(left(sleeveRow));
        add(Box.createVerticalStrut(16));

        // collar
        add(left(Theme.caption("Collar")));
        add(Box.createVerticalStrut(8));
        JPanel collarRow = new JPanel(new GridLayout(1, 4, 6, 0));
        collarRow.setOpaque(false);
        ButtonGroup collarGroup = new ButtonGroup();
        for (CollarType c : CollarType.values()) {
            OptionCard card = new OptionCard(c == CollarType.NONE ? "None" : c.getDisplayName(), c);
            card.addActionListener(e -> apply(new ChangeCollarCommand(controller.getModel(), c)));
            collarGroup.add(card);
            collarCards.put(c, card);
            collarRow.add(card);
        }
        collarRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        add(left(collarRow));
        add(Box.createVerticalStrut(16));

        // pocket
        add(left(Theme.caption("Pocket")));
        add(Box.createVerticalStrut(8));
        add(left(segments(PocketOption.values(), pocketButtons, o -> o == PocketOption.LEFT_CHEST ? "Left chest" : o.getDisplayName(),
                o -> apply(new ChangePocketCommand(controller.getModel(), o)))));
        add(Box.createVerticalStrut(16));

        // material
        add(left(Theme.caption("Material")));
        add(Box.createVerticalStrut(8));
        fabricBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
                Fabric f = (Fabric) value;
                String text = f == null ? "" : String.format(Locale.ROOT, "%s   ·   price ×%.1f", f.getName(), f.getPriceMultiplier());
                return super.getListCellRendererComponent(list, text, index, sel, focus);
            }
        });
        Theme.styleCombo(fabricBox);
        fabricBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        fabricBox.addActionListener(e -> apply(new ChangeFabricCommand(controller.getModel(), (Fabric) fabricBox.getSelectedItem())));
        add(left(fabricBox));
        add(Box.createVerticalStrut(16));

        // colour
        JPanel colourHeader = new JPanel(new BorderLayout());
        colourHeader.setOpaque(false);
        colourHeader.add(Theme.caption("Colour"), BorderLayout.WEST);
        colourHeader.add(colorValue, BorderLayout.EAST);
        colourHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        add(left(colourHeader));
        add(Box.createVerticalStrut(8));
        JPanel grid = new JPanel(new GridLayout(2, 7, 2, 4));
        grid.setOpaque(false);
        for (int i = 0; i < SWATCHES.length; i++) {
            int rgb = SWATCHES[i];
            SwatchButton b = new SwatchButton(new Color(rgb), SWATCH_NAMES[i]);
            b.addActionListener(e -> apply(new ChangeColorCommand(controller.getModel(), rgb)));
            swatches.add(b);
            grid.add(b);
        }
        SwatchButton custom = new SwatchButton(null, "Custom colour...");
        custom.addActionListener(e -> chooseColor());
        grid.add(custom);
        grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        add(left(grid));
        add(Box.createVerticalStrut(16));

        // colour blocking (like Nike By You): sleeves and collar / cuffs in their own colour
        JPanel blockHeader = new JPanel(new BorderLayout());
        blockHeader.setOpaque(false);
        blockHeader.add(Theme.caption("Colour blocking"), BorderLayout.WEST);
        blockHeader.add(Theme.muted("+" + PriceCalculator.format(PriceCalculator.COLOR_BLOCK_PRICE)), BorderLayout.EAST);
        blockHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        add(left(blockHeader));
        add(Box.createVerticalStrut(6));
        for (ColorZone zone : ColorZone.values()) {
            add(left(blockRow(zone.getDisplayName(), zone)));
            add(Box.createVerticalStrut(8));
        }
        add(Box.createVerticalStrut(16));

        // size
        JPanel sizeHeader = new JPanel(new BorderLayout());
        sizeHeader.setOpaque(false);
        sizeHeader.add(Theme.caption("Size"), BorderLayout.WEST);
        FlatButton findSize = new FlatButton("Find my size →", Icons.of(Icons.Kind.RULER, 14, Theme.ACCENT_TEXT), FlatButton.Style.LINK);
        findSize.addActionListener(e -> openSizeRecommender.run());
        sizeHeader.add(findSize, BorderLayout.EAST);
        sizeHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        add(left(sizeHeader));
        add(Box.createVerticalStrut(8));
        add(left(segments(Size.values(), sizeButtons, Size::name,
                s -> apply(new ChangeSizeCommand(controller.getModel(), s)))));

        controller.getModel().addListener(this::showDesign);
        showDesign(controller.getModel().getShirt());
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    /** A row of joined toggle buttons (segmented control). */
    private <E> JPanel segments(E[] values, Map<E, JToggleButton> into,
                                java.util.function.Function<E, String> label, java.util.function.Consumer<E> action) {
        JPanel p = new JPanel(new GridLayout(1, values.length, 4, 0));
        p.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (E value : values) {
            JToggleButton b = new JToggleButton(label.apply(value)) {
                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    RoundRectangle2D r = new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                    if (isSelected()) {
                        g.setPaint(Theme.accentPaint(0, getWidth()));
                    } else {
                        g.setColor(getModel().isRollover() ? Theme.CARD_HOVER : Theme.CARD);
                    }
                    g.fill(r);
                    g.setColor(isSelected() ? new Color(255, 255, 255, 30) : Theme.BORDER);
                    g.draw(r);
                    g.dispose();
                    setForeground(isSelected() ? Color.WHITE : Theme.DARK_TEXT);
                    super.paintComponent(g0);
                }
            };
            b.setContentAreaFilled(false);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setRolloverEnabled(true);
            b.setFont(Theme.SMALL.deriveFont(java.awt.Font.BOLD));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> {
                if (b.isSelected()) {
                    action.accept(value);
                }
            });
            group.add(b);
            into.put(value, b);
            p.add(b);
        }
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        p.setPreferredSize(new Dimension(260, 34));
        return p;
    }

    private void chooseColor() {
        Color current = new Color(controller.getModel().getShirt().getColorRgb());
        Color chosen = JColorChooser.showDialog(this, "Shirt colour", current);
        if (chosen != null) {
            apply(new ChangeColorCommand(controller.getModel(), chosen.getRGB()));
        }
    }

    /** One colour-blocking row: a label, "same as body" and a few colours plus a custom one. */
    private JPanel blockRow(String label, ColorZone part) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setOpaque(false);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setForeground(Theme.DARK_TEXT);
        l.setFont(Theme.SMALL);
        JLabel state = Theme.muted("");
        blockStates.put(part, state);
        head.add(l, BorderLayout.WEST);
        head.add(state, BorderLayout.EAST);
        box.add(head, BorderLayout.NORTH);
        JPanel swatchRow = new JPanel(new GridLayout(1, BLOCK_COLOURS.length + 2, 2, 0));
        swatchRow.setOpaque(false);
        SwatchButton same = new SwatchButton(new Color(controller.getModel().getShirt().getColorRgb()), "Same colour as the body");
        same.addActionListener(e -> apply(new ChangeBlockColorCommand(controller.getModel(), part, null)));
        sameButtons.put(part, same);
        swatchRow.add(same);
        List<SwatchButton> list = new ArrayList<>();
        for (int rgb : BLOCK_COLOURS) {
            SwatchButton b = new SwatchButton(new Color(rgb), label + String.format(" #%06X", rgb));
            b.addActionListener(e -> apply(new ChangeBlockColorCommand(controller.getModel(), part, rgb)));
            list.add(b);
            swatchRow.add(b);
        }
        SwatchButton custom = new SwatchButton(null, label + ": custom colour...");
        custom.addActionListener(e -> {
            Shirt shirt = controller.getModel().getShirt();
            Color current = new Color(shirt.getZoneColorRgb(part));
            Color chosen = JColorChooser.showDialog(this, label + " colour", current);
            if (chosen != null) {
                apply(new ChangeBlockColorCommand(controller.getModel(), part, chosen.getRGB()));
            }
        });
        swatchRow.add(custom);
        blockSwatches.put(part, list);
        box.add(swatchRow, BorderLayout.CENTER);
        box.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        return box;
    }

    /** Runs a command unless the controls are being synchronised; shows the old design again if rejected. */
    private void apply(Command command) {
        if (updating) {
            return;
        }
        if (!controller.execute(command)) {
            showDesign(controller.getModel().getShirt());
        }
    }

    private void showDesign(Shirt shirt) {
        updating = true;
        try {
            sleeveCards.get(shirt.getSleeves()).setSelected(true);
            collarCards.get(shirt.getCollar()).setSelected(true);
            pocketButtons.get(shirt.getPocket()).setSelected(true);
            sizeButtons.get(shirt.getSize()).setSelected(true);
            fabricBox.setSelectedItem(shirt.getFabric());
            for (SwatchButton b : swatches) {
                b.setSelectedSwatch((b.getColor().getRGB() & 0xFFFFFF) == shirt.getColorRgb());
            }
            colorValue.setText(shirt.getColorHex());
            for (ColorZone part : ColorZone.values()) {
                Integer own = shirt.getZoneColorOverride(part);
                SwatchButton same = sameButtons.get(part);
                boolean cuffs = part == ColorZone.CUFFS;
                same.setColor(new Color(cuffs ? shirt.getSleeveColorRgb() : shirt.getColorRgb()));
                same.setToolTipText(cuffs ? "Same colour as the sleeves" : "Same colour as the body");
                same.setSelectedSwatch(own == null);
                String state = own == null ? (cuffs ? "same as sleeves" : "same as body") : String.format("#%06X", own);
                if (cuffs && shirt.getSleeves() == com.clothcraft.model.SleeveType.SLEEVELESS) {
                    state = "no sleeves";
                }
                blockStates.get(part).setText(state);
                for (SwatchButton b : blockSwatches.get(part)) {
                    b.setSelectedSwatch(own != null && (b.getColor().getRGB() & 0xFFFFFF) == own);
                }
            }
            repaint();
        } finally {
            updating = false;
        }
    }
}
