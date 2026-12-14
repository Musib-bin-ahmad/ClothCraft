package com.clothcraft.ui;

import com.clothcraft.command.AddStickerCommand;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The "Add" tab: create a graphic with AI, choose where to print (front, back, a sleeve),
 * upload or paste your own image, add text, get design ideas, choose the ink for new
 * graphics and pick from the built-in graphics library (filtered by category).
 */
public class StickerGalleryPanel extends JPanel {

    /** One graphic of the library (from graphics/index.txt). */
    private record Graphic(String name, String category, String label) {
        String path() {
            return ImageLoader.RESOURCE_PREFIX + "/graphics/" + name + ".png";
        }
    }

    private static final int[] INKS = {-1, 0xFFFFFF, 0x1E1E1E, 0x8B5CF6, 0xEC4899, 0xC62828, 0xD4A93C, 0x3B82F6};
    private static final String[] INK_NAMES = {"Automatic", "White", "Black", "Violet", "Pink", "Red", "Gold", "Blue"};

    private final DesignController controller;
    private final SelectionModel selection;
    private final ImageUploader uploader;
    private final PrintActions actions;
    private final Map<PrintArea, FlatButton> areaChips = new EnumMap<>(PrintArea.class);
    private final List<Graphic> library = loadLibrary();
    private final JPanel grid = new JPanel(new GridLayout(0, 5, 6, 6));
    private final Map<String, FlatButton> categoryChips = new LinkedHashMap<>();
    private final List<SwatchButton> inkSwatches = new ArrayList<>();
    private final FlatButton ideas = new FlatButton("Design ideas", Icons.sparkle(16, Theme.ACCENT_TEXT), FlatButton.Style.GHOST);
    private Runnable openNameNumber = () -> { };
    private Runnable openLabel = () -> { };
    private String category = "All";
    private Integer chosenInk; // null = automatic

    public StickerGalleryPanel(DesignController controller, SelectionModel selection, ImageUploader uploader, PrintActions actions) {
        this.controller = controller;
        this.selection = selection;
        this.uploader = uploader;
        this.actions = actions;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        AiCard ai = new AiCard();
        ai.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        add(left(ai));
        add(Box.createVerticalStrut(16));

        add(left(Theme.caption("Print on")));
        add(Box.createVerticalStrut(8));
        JPanel chips = new JPanel(new GridLayout(0, 2, 6, 6));
        chips.setOpaque(false);
        for (PrintArea area : PrintArea.values()) {
            FlatButton chip = new FlatButton(area.getDisplayName(), FlatButton.Style.DARK);
            chip.setFont(Theme.SMALL.deriveFont(java.awt.Font.BOLD));
            chip.addActionListener(e -> selection.setActiveArea(area));
            areaChips.put(area, chip);
            chips.add(chip);
        }
        chips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        add(left(chips));
        FlatButton labelLink = new FlatButton("Inside neck label: brand, size, care →", FlatButton.Style.LINK);
        labelLink.setToolTipText("Prints a tagless label inside the back of the neck (Ctrl+L)");
        labelLink.addActionListener(e -> openLabel.run());
        add(left(labelLink));
        add(Box.createVerticalStrut(14));

        UploadCard upload = new UploadCard();
        upload.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        add(left(upload));
        add(Box.createVerticalStrut(8));
        JPanel row = new JPanel(new GridLayout(1, 2, 6, 0));
        row.setOpaque(false);
        FlatButton text = new FlatButton("Add text", Icons.of(Icons.Kind.TEXT, 16, Theme.TEXT), FlatButton.Style.GHOST);
        text.addActionListener(e -> addText());
        FlatButton paste = new FlatButton("Paste", FlatButton.Style.GHOST);
        paste.setToolTipText("Paste a picture, an image file or text you copied anywhere (Ctrl+V)");
        paste.addActionListener(e -> actions.paste());
        row.add(text);
        row.add(paste);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        add(left(row));
        add(Box.createVerticalStrut(8));
        ideas.setToolTipText("Different placements and colours for the selected print (Ctrl+I)");
        ideas.addActionListener(e -> actions.designIdeas());
        JPanel ideasRow = new JPanel(new GridLayout(1, 2, 6, 0));
        ideasRow.setOpaque(false);
        FlatButton nameNumber = new FlatButton("Name & no.", Icons.of(Icons.Kind.SHIRT, 16, Theme.TEXT), FlatButton.Style.GHOST);
        nameNumber.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        ideas.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        nameNumber.setToolTipText("Name and number like a team jersey (Ctrl+J)");
        nameNumber.addActionListener(e -> openNameNumber.run());
        ideasRow.add(nameNumber);
        ideasRow.add(ideas);
        ideasRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        add(left(ideasRow));
        add(Box.createVerticalStrut(18));

        // ink for new graphics
        add(left(Theme.caption("Ink for new graphics")));
        add(Box.createVerticalStrut(6));
        JPanel inks = new JPanel(new GridLayout(1, 0, 2, 0));
        inks.setOpaque(false);
        for (int i = 0; i < INKS.length; i++) {
            int rgb = INKS[i];
            SwatchButton b = rgb < 0 ? new AutoSwatch() : new SwatchButton(new Color(rgb), INK_NAMES[i]);
            b.setToolTipText(INK_NAMES[i]);
            b.addActionListener(e -> {
                chosenInk = rgb < 0 ? null : rgb;
                refreshInks();
            });
            inkSwatches.add(b);
            inks.add(b);
        }
        SwatchButton custom = new SwatchButton(null, "Custom ink...");
        custom.addActionListener(e -> {
            Color c = JColorChooser.showDialog(this, "Ink colour", chosenInk == null ? Color.WHITE : new Color(chosenInk));
            if (c != null) {
                chosenInk = c.getRGB() & 0xFFFFFF;
                refreshInks();
            }
        });
        inks.add(custom);
        inks.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        add(left(inks));
        add(Box.createVerticalStrut(18));

        // library
        add(left(Theme.caption("Graphics library")));
        add(Box.createVerticalStrut(8));
        JPanel cats = new JPanel(new GridLayout(0, 4, 4, 4));
        cats.setOpaque(false);
        List<String> names = new ArrayList<>(List.of("All"));
        for (Graphic g : library) {
            if (!names.contains(g.category())) {
                names.add(g.category());
            }
        }
        for (String c : names) {
            FlatButton chip = new FlatButton(c, FlatButton.Style.DARK);
            chip.setFont(Theme.SMALL);
            chip.setBorder(BorderFactory.createEmptyBorder(4, 3, 4, 3));
            chip.addActionListener(e -> {
                category = c;
                fillGrid();
            });
            categoryChips.put(c, chip);
            cats.add(chip);
        }
        int catRows = (categoryChips.size() + 3) / 4;
        cats.setPreferredSize(new Dimension(300, catRows * 34));
        cats.setMaximumSize(new Dimension(Integer.MAX_VALUE, catRows * 34));
        add(left(cats));
        add(Box.createVerticalStrut(6));
        grid.setOpaque(false);
        add(left(grid));
        fillGrid();
        refreshInks();

        selection.addAreaListener(a -> refreshChips());
        selection.addListener(s -> refreshChips());
        controller.getModel().addListener(s -> refreshChips());
        refreshChips();
    }

    /** Reads graphics/index.txt: name|category|label per line. */
    private static List<Graphic> loadLibrary() {
        List<Graphic> list = new ArrayList<>();
        try (InputStream in = StickerGalleryPanel.class.getResourceAsStream("/graphics/index.txt")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.strip();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    String[] p = line.split("\\|");
                    if (p.length >= 3) {
                        list.add(new Graphic(p[0].strip(), p[1].strip(), p[2].strip()));
                    }
                }
            }
        } catch (IOException e) {
            // no index: the library stays empty
        }
        return list;
    }

    private void fillGrid() {
        grid.removeAll();
        for (Graphic g : library) {
            if (category.equals("All") || g.category().equals(category)) {
                grid.add(tile(g));
            }
        }
        for (Map.Entry<String, FlatButton> e : categoryChips.entrySet()) {
            e.getValue().setActive(e.getKey().equals(category));
        }
        grid.revalidate();
        grid.repaint();
        revalidate();
    }

    private void refreshChips() {
        boolean sleeves = controller.getModel().getShirt().getSleeves() != SleeveType.SLEEVELESS;
        for (Map.Entry<PrintArea, FlatButton> e : areaChips.entrySet()) {
            boolean enabled = !e.getKey().isSleeve() || sleeves;
            e.getValue().setEnabled(enabled);
            e.getValue().setActive(enabled && selection.getActiveArea() == e.getKey());
            e.getValue().setToolTipText(e.getKey().isSleeve() && !sleeves
                    ? "Sleeveless shirt – choose sleeves in the Shirt tab" : "Add new prints to the " + e.getKey().getDisplayName().toLowerCase());
        }
        ideas.setEnabled(!controller.getModel().getShirt().getStickers().isEmpty());
    }

    private void refreshInks() {
        for (int i = 0; i < inkSwatches.size(); i++) {
            int rgb = INKS[i];
            inkSwatches.get(i).setSelectedSwatch(rgb < 0 ? chosenInk == null : chosenInk != null && chosenInk == rgb);
        }
    }

    private static JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    /** The big "Create with AI" card at the top. */
    private class AiCard extends JPanel {
        private boolean hover;

        AiCard() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(280, 72));
            setToolTipText("Describe a design – the AI draws it (Ctrl+G)");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    actions.openAiDialog();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            RoundRectangle2D r = new RoundRectangle2D.Double(1, 1, getWidth() - 3, getHeight() - 3, 16, 16);
            g.setPaint(new java.awt.GradientPaint(0, 0, new Color(139, 92, 246, hover ? 90 : 60), getWidth(), getHeight(),
                    new Color(236, 72, 153, hover ? 80 : 45)));
            g.fill(r);
            g.setPaint(Theme.accentPaint(0, getWidth()));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(r);
            Icons.sparkle(26, Color.WHITE).paintIcon(this, g, 16, getHeight() / 2 - 13);
            g.setColor(Color.WHITE);
            g.setFont(Theme.BOLD.deriveFont(14.5f));
            g.drawString("Create with AI", 56, getHeight() / 2 - 3);
            g.setFont(Theme.SMALL);
            g.setColor(new Color(0xE9D5FF));
            g.drawString("Describe it – AI draws it for you", 56, getHeight() / 2 + 15);
            g.dispose();
        }
    }

    /** "Automatic" ink: half black, half white. */
    private static class AutoSwatch extends SwatchButton {
        AutoSwatch() {
            super(Color.WHITE, "Automatic");
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double d = Math.min(getWidth(), getHeight()) - 6;
            double x = (getWidth() - d) / 2, y = (getHeight() - d) / 2;
            g.setColor(new Color(0x1E1E1E));
            g.fill(new java.awt.geom.Arc2D.Double(x, y, d, d, 90, 180, java.awt.geom.Arc2D.PIE));
            g.dispose();
        }
    }

    /** A big dashed drop-zone style button for uploads. */
    private class UploadCard extends JPanel {
        private boolean hover;

        UploadCard() {
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(260, 80));
            setToolTipText("Upload a PNG or JPG – or drag a file onto a pattern piece, or paste with Ctrl+V");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    chooseFile();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            RoundRectangle2D r = new RoundRectangle2D.Double(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
            g.setColor(hover ? Theme.ACCENT_LIGHT : Theme.CARD);
            g.fill(r);
            g.setColor(hover ? Theme.ACCENT : Theme.BORDER_STRONG);
            g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{5f, 4f}, 0f));
            g.draw(r);
            Icons.of(Icons.Kind.IMAGE, 26, hover ? Theme.ACCENT_TEXT : Theme.TEXT).paintIcon(this, g, 18, getHeight() / 2 - 13);
            g.setFont(Theme.BOLD);
            g.setColor(Theme.TEXT);
            g.drawString("Upload image", 58, getHeight() / 2 - 4);
            g.setFont(Theme.SMALL);
            g.setColor(Theme.MUTED);
            g.drawString("PNG / JPG · drop, paste or click", 58, getHeight() / 2 + 13);
            g.dispose();
        }
    }

    public void chooseFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Images (*.png, *.jpg, *.jpeg, *.svg)", "png", "jpg", "jpeg", "svg"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            uploader.upload(chooser.getSelectedFile(), selection.getActiveArea());
        }
    }

    private JButton tile(Graphic graphic) {
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isRollover()) {
                    g.setPaint(Theme.accentPaint(0, getWidth()));
                } else {
                    g.setColor(Theme.CARD);
                }
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 10, 10));
                g.dispose();
                super.paintComponent(g0);
            }
        };
        BufferedImage img = ImageLoader.loadOrNull(graphic.path());
        if (img != null) {
            int s = 34;
            int w = img.getWidth() >= img.getHeight() ? s : s * img.getWidth() / img.getHeight();
            int h = img.getHeight() >= img.getWidth() ? s : s * img.getHeight() / img.getWidth();
            b.setIcon(new ImageIcon(img.getScaledInstance(w, h, Image.SCALE_SMOOTH)));
        } else {
            b.setText(graphic.label());
        }
        b.setToolTipText(graphic.label() + "  ·  " + graphic.category());
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setRolloverEnabled(true);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setPreferredSize(new Dimension(50, 50));
        b.addActionListener(e -> addGraphic(graphic));
        return b;
    }

    private int defaultInk() {
        return Theme.contrastInk(controller.getModel().getShirt().getColorRgb());
    }

    private void addGraphic(Graphic graphic) {
        try {
            ImageLoader.load(graphic.path());
        } catch (IOException e) {
            controller.showError("Cannot use this image", e.getMessage());
            return;
        }
        Sticker sticker = new Sticker(graphic.path(), selection.getActiveArea());
        sticker.setTintRgb(chosenInk != null ? chosenInk : defaultInk());
        if (addSticker(sticker)) {
            Toast.show(this, "“" + graphic.label() + "” added  ·  Ctrl+I for design ideas");
        }
    }

    public void setOpenLabel(Runnable openLabel) {
        this.openLabel = openLabel;
    }

    public void setOpenNameNumber(Runnable openNameNumber) {
        this.openNameNumber = openNameNumber;
    }

    /**
     * Adds a text layer on the active piece and opens the text editor right next to it:
     * type several lines, pick a font (also Urdu / Arabic calligraphy), alignment and style.
     */
    public void addText() {
        actions.addTextInPlace();
    }

    private boolean addSticker(Sticker sticker) {
        if (controller.execute(new AddStickerCommand(controller.getModel(), sticker))) {
            selection.setSelected(sticker);
            return true;
        }
        return false;
    }
}
