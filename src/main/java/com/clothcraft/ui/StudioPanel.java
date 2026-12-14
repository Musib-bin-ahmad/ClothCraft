package com.clothcraft.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The "Studio" tab: how the 3D shirt is shown – key light direction and brightness, the
 * fabric's sheen, the backdrop colour, the turntable and the pattern markings in the editor.
 * These settings change only the presentation, not the design (so they are not undo steps).
 */
public class StudioPanel extends JPanel {

    private static final Color[] BACKDROPS = {null, new Color(0x3A3F4A), new Color(0xD9D6CF), new Color(0xF2F2F2),
            new Color(0xE8DCC8), new Color(0x1F2A44), new Color(0x4B3A6B)};
    private static final String[] BACKDROP_NAMES = {"Dark studio", "Slate", "Concrete", "White", "Sand", "Navy", "Plum"};

    private final ShirtCanvas viewer;
    private final JSlider angle = slider(-90, 90, 0);
    private final JSlider brightness = slider(50, 150, 100);
    private final JSlider sheen = slider(0, 300, 100);
    private final JLabel angleValue = Theme.muted("0°");
    private final JLabel brightnessValue = Theme.muted("100 %");
    private final JLabel sheenValue = Theme.muted("100 %");
    private final List<SwatchButton> backdropButtons = new ArrayList<>();
    private final JCheckBox turntable = check("Auto-rotate 3D (turntable)");
    private final JCheckBox markings = check("Pattern markings (grid, rulers, sizes)");
    private Color backdrop;

    public StudioPanel(ShirtCanvas viewer, Consumer<Boolean> setMarkings) {
        this.viewer = viewer;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        add(left(Theme.caption("Key light")));
        add(Box.createVerticalStrut(6));
        add(left(row("Angle", angle, angleValue)));
        add(left(row("Brightness", brightness, brightnessValue)));
        add(Box.createVerticalStrut(12));
        add(left(Theme.caption("Fabric")));
        add(Box.createVerticalStrut(6));
        add(left(row("Sheen", sheen, sheenValue)));
        add(Box.createVerticalStrut(12));

        add(left(Theme.caption("Backdrop")));
        add(Box.createVerticalStrut(6));
        JPanel swatches = new JPanel(new GridLayout(1, BACKDROPS.length + 1, 2, 0));
        swatches.setOpaque(false);
        for (int i = 0; i < BACKDROPS.length; i++) {
            Color c = BACKDROPS[i];
            SwatchButton b = new SwatchButton(c == null ? Theme.STUDIO_TOP : c, BACKDROP_NAMES[i]);
            b.addActionListener(e -> {
                backdrop = c;
                apply();
            });
            backdropButtons.add(b);
            swatches.add(b);
        }
        SwatchButton custom = new SwatchButton(null, "Custom backdrop colour...");
        custom.addActionListener(e -> {
            Color chosen = JColorChooser.showDialog(this, "Backdrop colour", backdrop == null ? Theme.STUDIO_TOP : backdrop);
            if (chosen != null) {
                backdrop = chosen;
                apply();
            }
        });
        swatches.add(custom);
        swatches.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        add(left(swatches));
        add(Box.createVerticalStrut(14));

        add(left(Theme.caption("Details")));
        add(Box.createVerticalStrut(4));
        add(left(turntable));
        add(left(markings));
        markings.setSelected(true);
        add(Box.createVerticalStrut(14));

        FlatButton reset = new FlatButton("Reset studio to defaults", FlatButton.Style.GHOST);
        reset.addActionListener(e -> reset());
        JPanel resetRow = new JPanel(new GridLayout(1, 1));
        resetRow.setOpaque(false);
        resetRow.add(reset);
        resetRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        add(left(resetRow));

        angle.addChangeListener(e -> apply());
        brightness.addChangeListener(e -> apply());
        sheen.addChangeListener(e -> apply());
        turntable.addActionListener(e -> viewer.setAutoRotate(turntable.isSelected()));
        markings.addActionListener(e -> setMarkings.accept(markings.isSelected()));
        apply();
    }

    /** Sends the settings to the 3D view. */
    private void apply() {
        angleValue.setText(angle.getValue() + "°");
        brightnessValue.setText(brightness.getValue() + " %");
        sheenValue.setText(sheen.getValue() + " %");
        for (int i = 0; i < BACKDROPS.length; i++) {
            backdropButtons.get(i).setSelectedSwatch(BACKDROPS[i] == null ? backdrop == null : BACKDROPS[i].equals(backdrop));
        }
        viewer.setStudio(angle.getValue(), brightness.getValue() / 100.0, sheen.getValue() / 100.0, backdrop);
    }

    private void reset() {
        angle.setValue(0);
        brightness.setValue(100);
        sheen.setValue(100);
        backdrop = null;
        markings.setSelected(true);
        markings.getActionListeners()[0].actionPerformed(null);
        apply();
    }

    /** Keeps the turntable check box in step when the 3D toolbar button is used. */
    public void syncTurntable() {
        turntable.setSelected(viewer.isAutoRotate());
    }

    private static JSlider slider(int min, int max, int value) {
        JSlider s = new JSlider(min, max, value);
        s.setOpaque(false);
        return s;
    }

    private static JCheckBox check(String text) {
        JCheckBox c = new JCheckBox(text);
        c.setOpaque(false);
        c.setForeground(Theme.TEXT);
        c.setFont(Theme.SMALL);
        return c;
    }

    private static JPanel row(String name, JSlider slider, JLabel value) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        JLabel l = new JLabel(name);
        l.setForeground(Theme.DARK_TEXT);
        l.setFont(Theme.SMALL);
        l.setPreferredSize(new Dimension(70, 24));
        value.setPreferredSize(new Dimension(44, 24));
        p.add(l, BorderLayout.WEST);
        p.add(slider, BorderLayout.CENTER);
        p.add(value, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        return p;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }
}
