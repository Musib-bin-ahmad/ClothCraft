package com.clothcraft.ui;

import com.clothcraft.command.ApplyDesignCommand;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignValidator;
import com.clothcraft.service.Personalization;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Name &amp; number personalisation (like Nike By You team jerseys): the customer types a
 * name and a number, picks colours and a font, and sees the back of the shirt update
 * live. "Add to shirt" adds the text layers as one undo step.
 */
public class NameNumberDialog extends JDialog {

    private static final int[] INKS = {0xFFFFFF, 0x1E1E1E, 0xF5C518, 0xC62828, 0x1F4FA8, 0x2E7D32, 0x8B5CF6};
    private static final String[] FONT_WISH = {"Default (bold block)", "Impact", "Arial Black", "Bahnschrift",
            "Georgia", "Times New Roman", "Courier New", "Serif", "SansSerif", "Monospaced"};

    private final DesignController controller;
    private final JTextField name = new JTextField("SMITH", 14);
    private final JTextField number = new JTextField("10", 4);
    private final JComboBox<String> font = new JComboBox<>(availableFonts());
    private final JCheckBox arched = new JCheckBox("Arched name");
    private final JCheckBox chest = new JCheckBox("Small number on the chest");
    private final JLabel error = new JLabel(" ");
    private final List<SwatchButton> inkButtons = new ArrayList<>();
    private final List<SwatchButton> outlineButtons = new ArrayList<>();
    private final Preview preview = new Preview();
    private int ink;
    private Integer outline;
    private Shirt result;

    public NameNumberDialog(Window owner, DesignController controller) {
        super(owner, "Name & number", ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        int shirtRgb = controller.getModel().getShirt().getColorRgb();
        ink = Theme.contrastInk(shirtRgb) == 0xFFFFFF ? 0xFFFFFF : 0x1E1E1E;
        outline = null;

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Name & number", Icons.of(Icons.Kind.SHIRT, 20, Theme.ACCENT_TEXT), JLabel.LEADING);
        title.setFont(Theme.SECTION.deriveFont(16f));
        title.setForeground(Theme.TEXT);
        form.add(left(title));
        form.add(Box.createVerticalStrut(4));
        form.add(left(Theme.muted("Like a team jersey: the name across the shoulders, a big number below.")));
        form.add(Box.createVerticalStrut(14));

        form.add(left(label("Name")));
        form.add(left(limit(name)));
        form.add(Box.createVerticalStrut(10));
        form.add(left(label("Number (0 – 999)")));
        form.add(left(limit(number)));
        form.add(Box.createVerticalStrut(10));
        form.add(left(label("Font")));
        Theme.styleCombo(font);
        form.add(left(limit(font)));
        form.add(Box.createVerticalStrut(10));
        form.add(left(label("Colour")));
        form.add(left(swatchRow(inkButtons, false)));
        form.add(Box.createVerticalStrut(10));
        form.add(left(label("Outline")));
        form.add(left(swatchRow(outlineButtons, true)));
        form.add(Box.createVerticalStrut(10));
        for (JCheckBox c : new JCheckBox[]{arched, chest}) {
            c.setOpaque(false);
            c.setForeground(Theme.TEXT);
            c.addActionListener(e -> refresh());
            form.add(left(c));
        }
        chest.setSelected(true);
        form.add(Box.createVerticalStrut(8));
        error.setForeground(new Color(0xF87171));
        form.add(left(error));

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        FlatButton add = new FlatButton("Add to shirt", FlatButton.Style.ACCENT);
        cancel.addActionListener(e -> dispose());
        add.addActionListener(e -> {
            if (result != null && controller.execute(new ApplyDesignCommand(controller.getModel(), result))) {
                Toast.show(owner, "Name & number added  ·  Ctrl+Z to undo");
                dispose();
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(add);

        preview.setPreferredSize(new Dimension(340, 380));
        JPanel content = new JPanel(new BorderLayout(18, 14));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        content.add(form, BorderLayout.CENTER);
        content.add(preview, BorderLayout.EAST);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);

        DocumentListener d = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            public void changedUpdate(DocumentEvent e) {
            }
        };
        name.getDocument().addDocumentListener(d);
        number.getDocument().addDocumentListener(d);
        font.addActionListener(e -> refresh());
        refresh();
        pack();
        setLocationRelativeTo(owner);
    }

    private JPanel swatchRow(List<SwatchButton> list, boolean forOutline) {
        JPanel row = new JPanel(new GridLayout(1, 0, 2, 0));
        row.setOpaque(false);
        if (forOutline) {
            FlatButton none = new FlatButton("None", FlatButton.Style.GHOST);
            none.setFont(Theme.SMALL);
            none.addActionListener(e -> {
                outline = null;
                refresh();
            });
            row.add(none);
        }
        for (int rgb : INKS) {
            SwatchButton b = new SwatchButton(new Color(rgb), String.format("#%06X", rgb));
            b.addActionListener(e -> {
                if (forOutline) {
                    outline = rgb;
                } else {
                    ink = rgb;
                }
                refresh();
            });
            list.add(b);
            row.add(b);
        }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        return row;
    }

    /** Builds the personalised design and shows it, or shows why it is not possible. */
    private void refresh() {
        for (SwatchButton b : inkButtons) {
            b.setSelectedSwatch((b.getColor().getRGB() & 0xFFFFFF) == ink);
        }
        for (SwatchButton b : outlineButtons) {
            b.setSelectedSwatch(outline != null && (b.getColor().getRGB() & 0xFFFFFF) == outline);
        }
        String f = (String) font.getSelectedItem();
        Personalization.Style style = new Personalization.Style(ink, outline,
                f == null || f.startsWith("Default") ? null : f, arched.isSelected());
        try {
            Shirt design = Personalization.apply(controller.getModel().getShirt(), name.getText(), number.getText(),
                    style, chest.isSelected(), NameNumberDialog::aspect);
            new DesignValidator().validate(design);
            result = design;
            error.setText(" ");
        } catch (Exception ex) {
            result = null;
            error.setText(ex.getMessage());
        }
        preview.repaint();
    }

    /** Height / width of a print as it is drawn. */
    static double aspect(Sticker s) {
        BufferedImage img = StickerImages.imageFor(s);
        return img == null || img.getWidth() == 0 ? 1 : (double) img.getHeight() / img.getWidth();
    }

    private static String[] availableFonts() {
        List<String> installed = Arrays.asList(java.awt.GraphicsEnvironment
                .getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        List<String> out = new ArrayList<>();
        for (String f : FONT_WISH) {
            if (f.startsWith("Default") || installed.contains(f) || f.equals("Serif") || f.equals("SansSerif")
                    || f.equals("Monospaced")) {
                out.add(f);
            }
        }
        return out.toArray(new String[0]);
    }

    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.DARK_TEXT);
        l.setFont(Theme.SMALL);
        return l;
    }

    private static JComponent limit(JComponent c) {
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        return c;
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    /** The back of the shirt (and a little front) with the personalisation. */
    private class Preview extends JComponent {
        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            ShirtPainter.paintStudioBackground(g, getWidth(), getHeight());
            Shirt shirt = result != null ? result : controller.getModel().getShirt();
            double s = Math.min(getWidth() / Shirt.WIDTH, getHeight() / Shirt.HEIGHT) * 0.95;
            g.translate((getWidth() - Shirt.WIDTH * s) / 2, (getHeight() - Shirt.HEIGHT * s) / 2);
            g.scale(s, s);
            ShirtPainter.paintBack(g, shirt);
            g.dispose();
            g = (Graphics2D) g0.create();
            g.setColor(Theme.MUTED);
            g.setFont(Theme.SMALL);
            g.drawString("Back", 10, 18);
            g.dispose();
        }
    }
}
