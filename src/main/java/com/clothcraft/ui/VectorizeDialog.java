package com.clothcraft.ui;

import com.clothcraft.command.ReplaceStickerCommand;
import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.model.Sticker;
import com.clothcraft.persistence.ImageStore;
import com.clothcraft.service.VectorArt;
import com.clothcraft.service.Vectorizer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;

/**
 * "Convert to vector": traces an image print into outlines ({@link Vectorizer}), shows the
 * original and the vector version side by side (also zoomed in, where the difference
 * shows), and replaces the print with the vector version in one undo step.
 */
public class VectorizeDialog extends JDialog {

    private final DesignController controller;
    private final SelectionModel selection;
    private final Sticker print;
    private final BufferedImage source;
    private final JSpinner colours = new JSpinner(new SpinnerNumberModel(6, 1, 8, 1));
    private final JSlider smooth = new JSlider(0, 30, 10);
    private final JLabel status = Theme.muted(" ");
    private final FlatButton convert = new FlatButton("Convert to vector", FlatButton.Style.ACCENT);
    private final Preview before = new Preview("Original (pixels)");
    private final Preview after = new Preview("Vector (outlines)");
    private VectorArt result;
    private SwingWorker<VectorArt, Void> worker;

    public VectorizeDialog(Window owner, DesignController controller, SelectionModel selection, Sticker print,
                           BufferedImage source) {
        super(owner, "Convert to vector", ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.selection = selection;
        this.print = print;
        this.source = source;
        before.image = source;
        if (print.getTintRgb() != null) {
            colours.setValue(1); // a one-ink print stays one ink
        }

        JPanel previews = new JPanel(new GridLayout(1, 2, 12, 0));
        previews.setOpaque(false);
        previews.add(before);
        previews.add(after);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        controls.setOpaque(false);
        controls.add(label("Colours"));
        colours.setPreferredSize(new Dimension(56, 28));
        controls.add(colours);
        controls.add(label("Smoothness"));
        smooth.setOpaque(false);
        smooth.setPreferredSize(new Dimension(160, 28));
        controls.add(smooth);
        colours.addChangeListener(e -> retrace());
        smooth.addChangeListener(e -> {
            if (!smooth.getValueIsAdjusting()) {
                retrace();
            }
        });

        JLabel info = Theme.muted("<html>Vector prints are outlines instead of pixels: they stay sharp at any size and print "
                + "cleanly.<br>Best for logos, lettering and flat graphics. 1 colour = one ink you can recolour later. "
                + "Remove the background first.</html>");

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        cancel.addActionListener(e -> dispose());
        convert.addActionListener(e -> apply());
        convert.setEnabled(false);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(status);
        buttons.add(cancel);
        buttons.add(convert);

        JPanel south = new JPanel(new BorderLayout(0, 10));
        south.setOpaque(false);
        south.add(controls, BorderLayout.NORTH);
        south.add(info, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(16, 16, 14, 16));
        JLabel title = new JLabel("Convert “" + print.getDisplayName() + "” to vector");
        title.setFont(Theme.SECTION.deriveFont(16f));
        title.setForeground(Theme.TEXT);
        content.add(title, BorderLayout.NORTH);
        content.add(previews, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(820, 600);
        setLocationRelativeTo(owner);
        retrace();
    }

    private static JLabel label(String s) {
        JLabel l = new JLabel(s);
        l.setForeground(Theme.TEXT);
        return l;
    }

    /** Traces again in the background with the current settings. */
    private void retrace() {
        if (worker != null) {
            worker.cancel(true);
        }
        int k = (Integer) colours.getValue();
        double s = smooth.getValue() / 10.0;
        convert.setEnabled(false);
        status.setText("Tracing…");
        worker = new SwingWorker<>() {
            @Override
            protected VectorArt doInBackground() {
                return Vectorizer.trace(source, k, s);
            }

            @Override
            protected void done() {
                if (isCancelled()) {
                    return;
                }
                try {
                    result = get();
                    after.image = result.render(1600, k == 1 ? Integer.valueOf(0x1E1E1E) : null);
                    after.repaint();
                    status.setText(result.layers().size() + " colour layer(s)");
                    convert.setEnabled(!result.layers().isEmpty());
                } catch (Exception e) {
                    status.setText("Could not trace this picture.");
                }
            }
        };
        worker.execute();
    }

    /** Saves the SVG and swaps the print for the vector version (one undo step). */
    private void apply() {
        if (result == null) {
            return;
        }
        try {
            String path = ImageStore.inUserHome().saveSvg(result.toSvg(), print.getDisplayName() + "-vector");
            Sticker vector = new Sticker(path, print.getArea(), print.getX(), print.getY(), print.getScale());
            print.copyLookTo(vector);
            boolean oneInk = (Integer) colours.getValue() == 1;
            vector.setTintRgb(oneInk ? (print.getTintRgb() != null ? print.getTintRgb()
                    : Theme.contrastInk(controller.getModel().getShirt().getColorRgb())) : null);
            if (controller.execute(new ReplaceStickerCommand(controller.getModel(), print, vector))) {
                selection.setSelected(vector);
                Toast.show(getOwner(), "Now a vector print – sharp at any size");
            }
            dispose();
        } catch (SaveLoadException e) {
            status.setText(e.getMessage());
        }
    }

    /** A picture with a zoomed-in corner below it (the zoom shows pixels vs. clean outlines). */
    private static final class Preview extends JComponent {
        final String caption;
        BufferedImage image;

        Preview(String caption) {
            this.caption = caption;
            setPreferredSize(new Dimension(380, 400));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            int cell = 12;
            for (int y = 0; y < getHeight(); y += cell) {
                for (int x = 0; x < getWidth(); x += cell) {
                    g.setColor(((x / cell + y / cell) % 2 == 0) ? new Color(0xE9E9EC) : new Color(0xD8D8DD));
                    g.fillRect(x, y, cell, cell);
                }
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int top = 24;
            int half = (getHeight() - top) / 2;
            if (image != null) {
                double s = Math.min((getWidth() - 16.0) / image.getWidth(), (half - 8.0) / image.getHeight());
                int w = (int) (image.getWidth() * s), h = (int) (image.getHeight() * s);
                g.drawImage(image, (getWidth() - w) / 2, top, w, h, null);
                // zoom: the middle quarter, 4 × bigger (nearest neighbour shows the real pixels)
                int zw = image.getWidth() / 4, zh = image.getHeight() / 4;
                int zx = image.getWidth() * 3 / 8, zy = image.getHeight() * 3 / 8;
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                double zs = Math.min((getWidth() - 16.0) / zw, (half - 16.0) / zh);
                int dw = (int) (zw * zs), dh = (int) (zh * zs);
                g.drawImage(image, (getWidth() - dw) / 2, top + half + 8, (getWidth() - dw) / 2 + dw, top + half + 8 + dh,
                        zx, zy, zx + zw, zy + zh, null);
                g.setColor(new Color(0, 0, 0, 90));
                g.drawRect((getWidth() - dw) / 2, top + half + 8, dw, dh);
            }
            g.setColor(new Color(0x2A2E37));
            g.fillRect(0, 0, getWidth(), 22);
            g.setColor(Theme.TEXT);
            g.setFont(Theme.BOLD);
            g.drawString(caption + "  ·  bottom: zoomed in", 6, 16);
            g.dispose();
        }
    }
}
