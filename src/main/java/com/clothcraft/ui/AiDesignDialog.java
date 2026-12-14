package com.clothcraft.ui;

import com.clothcraft.ai.AiProvider;
import com.clothcraft.ai.ImageGenerators;
import com.clothcraft.ai.GenerationException;
import com.clothcraft.ai.ImageGenerator;
import com.clothcraft.ai.PromptBuilder;
import com.clothcraft.persistence.AppSettings;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/**
 * "Create with AI": the customer says what they want, ClothCraft writes a print-ready
 * prompt (which can still be edited), the AI draws the picture, and the result goes
 * through the background remover onto the shirt.
 */
public class AiDesignDialog extends JDialog {

    private static final String[] EXAMPLES = {
            "A tiger wearing sunglasses", "Retro surf van at sunset", "Koi fish with Japanese waves",
            "Astronaut riding a skateboard", "Minimal mountain line art", "Roses and a dagger, tattoo style"
    };

    private final DesignController controller;
    private final SelectionModel selection;
    private final ImageUploader uploader;
    private final AppSettings settings;
    private final Supplier<ImageGenerator> generatorFactory;
    private final PromptBuilder builder = new PromptBuilder();

    private final JTextArea idea = new JTextArea(3, 30);
    private final JComboBox<PromptBuilder.Style> style = new JComboBox<>(PromptBuilder.Style.values());
    private final JComboBox<PromptBuilder.Palette> palette = new JComboBox<>(PromptBuilder.Palette.values());
    private final JTextField text = new JTextField(20);
    private final JTextArea prompt = new JTextArea(6, 30);
    private final JLabel status = Theme.muted(" ");
    private final JLabel service = Theme.muted(" ");
    private final FlatButton switchFree = new FlatButton("Use the free generator instead", FlatButton.Style.LINK);
    private final JProgressBar progress = new JProgressBar();
    private final JLabel preview = new JLabel("Your design appears here", SwingConstants.CENTER);
    private final FlatButton generate = new FlatButton("Generate design", Icons.sparkle(16, java.awt.Color.WHITE), FlatButton.Style.ACCENT);
    private final FlatButton use = new FlatButton("Use on the shirt", FlatButton.Style.ACCENT);
    private boolean promptEdited;
    private boolean updatingPrompt;
    private BufferedImage result;

    public AiDesignDialog(Window owner, DesignController controller, SelectionModel selection,
                          ImageUploader uploader, AppSettings settings) {
        this(owner, controller, selection, uploader, settings,
                () -> ImageGenerators.create(settings));
    }

    /** With a custom image generator (used for tests). */
    public AiDesignDialog(Window owner, DesignController controller, SelectionModel selection,
                          ImageUploader uploader, AppSettings settings, Supplier<ImageGenerator> generatorFactory) {
        super(owner, "Create with AI", ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.selection = selection;
        this.uploader = uploader;
        this.settings = settings;
        this.generatorFactory = generatorFactory;

        // ---------------------------------------------------------------- left: the brief
        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);
        JLabel title = new JLabel("What should the design show?", Icons.sparkle(20, Theme.ACCENT_TEXT), JLabel.LEADING);
        title.setFont(Theme.SECTION.deriveFont(16f));
        title.setForeground(Theme.TEXT);
        form.add(left(title));
        form.add(Box.createVerticalStrut(4));
        form.add(left(Theme.muted("Describe it like the customer would – ClothCraft writes the AI prompt.")));
        form.add(Box.createVerticalStrut(10));
        idea.setLineWrap(true);
        idea.setWrapStyleWord(true);
        styleArea(idea);
        form.add(left(scroll(idea, 70)));
        form.add(Box.createVerticalStrut(8));
        JPanel examples = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 4));
        examples.setOpaque(false);
        for (String ex : EXAMPLES) {
            FlatButton chip = new FlatButton(ex, FlatButton.Style.GHOST);
            chip.setFont(Theme.SMALL);
            chip.setMargin(new java.awt.Insets(3, 8, 3, 8));
            chip.addActionListener(e -> idea.setText(ex));
            examples.add(chip);
        }
        examples.setPreferredSize(new Dimension(430, 72));
        form.add(left(examples));
        form.add(Box.createVerticalStrut(8));

        JPanel options = new JPanel(new GridLayout(0, 2, 8, 8));
        options.setOpaque(false);
        Theme.styleCombo(style);
        Theme.styleCombo(palette);
        options.add(label("Style"));
        options.add(style);
        options.add(label("Colours"));
        options.add(palette);
        options.add(label("Text in the design (optional)"));
        options.add(text);
        options.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        form.add(left(options));
        form.add(Box.createVerticalStrut(12));

        JPanel promptHeader = new JPanel(new BorderLayout());
        promptHeader.setOpaque(false);
        promptHeader.add(label("Prompt sent to the AI (you can edit it)"), BorderLayout.WEST);
        FlatButton reset = new FlatButton("Rewrite", FlatButton.Style.LINK);
        reset.addActionListener(e -> {
            promptEdited = false;
            updatePrompt();
        });
        promptHeader.add(reset, BorderLayout.EAST);
        promptHeader.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        form.add(left(promptHeader));
        prompt.setLineWrap(true);
        prompt.setWrapStyleWord(true);
        prompt.setFont(Theme.SMALL);
        styleArea(prompt);
        form.add(left(scroll(prompt, 110)));
        form.add(Box.createVerticalStrut(12));

        JPanel genRow = new JPanel(new BorderLayout(10, 0));
        genRow.setOpaque(false);
        genRow.add(generate, BorderLayout.WEST);
        progress.setIndeterminate(true);
        progress.setVisible(false);
        progress.setPreferredSize(new Dimension(120, 6));
        JPanel statusBox = new JPanel(new BorderLayout(0, 4));
        statusBox.setOpaque(false);
        statusBox.add(progress, BorderLayout.NORTH);
        statusBox.add(status, BorderLayout.CENTER);
        switchFree.setVisible(false);
        switchFree.addActionListener(e -> {
            settings.setProvider(AiProvider.FREE.name());
            try {
                settings.save();
            } catch (java.io.IOException ex) {
                // still used for this session
            }
            switchFree.setVisible(false);
            updateService();
            startGeneration();
        });
        JPanel statusSouth = new JPanel(new BorderLayout());
        statusSouth.setOpaque(false);
        statusSouth.add(switchFree, BorderLayout.WEST);
        statusBox.add(statusSouth, BorderLayout.SOUTH);
        genRow.add(statusBox, BorderLayout.CENTER);
        generate.setPreferredSize(new Dimension(190, 44));
        JPanel genWest = new JPanel(new BorderLayout());
        genWest.setOpaque(false);
        genWest.add(generate, BorderLayout.NORTH);
        genRow.remove(generate);
        genRow.add(genWest, BorderLayout.WEST);
        genRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
        form.add(left(genRow));
        form.add(Box.createVerticalStrut(6));
        form.add(left(service));

        // ---------------------------------------------------------------- right: the result
        preview.setForeground(Theme.MUTED);
        preview.setPreferredSize(new Dimension(380, 380));
        JPanel previewBox = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                int cell = 14;
                for (int y = 0; y < getHeight(); y += cell) {
                    for (int x = 0; x < getWidth(); x += cell) {
                        g.setColor(((x / cell + y / cell) % 2 == 0) ? new Color(0x2C3039) : new Color(0x23262D));
                        g.fillRect(x, y, cell, cell);
                    }
                }
                g.dispose();
            }
        };
        previewBox.setBorder(BorderFactory.createLineBorder(Theme.BORDER_STRONG));
        previewBox.add(preview, BorderLayout.CENTER);
        use.setEnabled(false);
        use.addActionListener(e -> useResult());
        FlatButton settingsButton = new FlatButton("AI settings…", FlatButton.Style.GHOST);
        settingsButton.addActionListener(e -> {
            new AiSettingsDialog(this, settings).setVisible(true);
            updateService();
        });
        FlatButton close = new FlatButton("Close", FlatButton.Style.GHOST);
        close.addActionListener(e -> dispose());
        JPanel resultButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        resultButtons.setOpaque(false);
        resultButtons.add(settingsButton);
        resultButtons.add(close);
        resultButtons.add(use);
        JPanel right = new JPanel(new BorderLayout(0, 12));
        right.setOpaque(false);
        JLabel where = Theme.muted("It will be printed on the " + selection.getActiveArea().getDisplayName().toLowerCase()
                + " (change it under Add › Print on).");
        right.add(previewBox, BorderLayout.CENTER);
        right.add(where, BorderLayout.NORTH);
        right.add(resultButtons, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(20, 0));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(18, 18, 16, 18));
        content.add(form, BorderLayout.CENTER);
        content.add(right, BorderLayout.EAST);
        setContentPane(content);
        setSize(980, 640);
        setLocationRelativeTo(owner);

        // keep the prompt up to date while the brief changes (unless the user edited it)
        DocumentListener changed = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                updatePrompt();
            }

            public void removeUpdate(DocumentEvent e) {
                updatePrompt();
            }

            public void changedUpdate(DocumentEvent e) {
                updatePrompt();
            }
        };
        idea.getDocument().addDocumentListener(changed);
        text.getDocument().addDocumentListener(changed);
        style.addActionListener(e -> updatePrompt());
        palette.addActionListener(e -> updatePrompt());
        prompt.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) {
                if (!updatingPrompt) {
                    promptEdited = true;
                }
            }

            public void removeUpdate(DocumentEvent e) {
                if (!updatingPrompt) {
                    promptEdited = true;
                }
            }

            public void changedUpdate(DocumentEvent e) {
            }
        });
        generate.addActionListener(e -> startGeneration());
        updatePrompt();
        updateService();
    }

    /** Shows which AI service is used, and a hint if Gemini has no key. */
    private void updateService() {
        AiProvider p = ImageGenerators.provider(settings);
        service.setText("<html>Image service: <b>" + p + "</b> · change it in AI settings</html>");
        if (p == AiProvider.GEMINI && settings.getApiKey().isBlank()) {
            showStatus("No Gemini key yet – open AI settings, or use the free generator.", true);
            switchFree.setVisible(true);
        }
    }

    /** Status text that wraps instead of stretching the dialog. */
    private void showStatus(String text, boolean error) {
        String safe = text.replace("&", "&amp;").replace("<", "&lt;");
        status.setText("<html><div style='width:235px'>" + (error ? "<font color='#F87171'>" + safe + "</font>" : safe)
                + "</div></html>");
    }

    private JComponent left(JComponent c) {
        c.setAlignmentX(LEFT_ALIGNMENT);
        return c;
    }

    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(Theme.DARK_TEXT);
        l.setFont(Theme.SMALL);
        return l;
    }

    private static void styleArea(JTextArea area) {
        area.setBackground(Theme.CARD);
        area.setForeground(Theme.TEXT);
        area.setCaretColor(Theme.TEXT);
        area.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
    }

    private static JScrollPane scroll(JTextArea area, int height) {
        JScrollPane s = new JScrollPane(area);
        s.setBorder(BorderFactory.createLineBorder(Theme.BORDER_STRONG));
        s.setPreferredSize(new Dimension(430, height));
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return s;
    }

    /** A simple name for the shirt colour, so the AI can choose contrasting colours. */
    private String shirtColourName() {
        int rgb = controller.getModel().getShirt().getColorRgb();
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        double lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
        String tone = lum < 0.2 ? "very dark" : lum < 0.45 ? "dark" : lum < 0.75 ? "medium" : "light";
        return tone + " (" + String.format("#%06X", rgb) + ")";
    }

    private void updatePrompt() {
        if (promptEdited) {
            return;
        }
        updatingPrompt = true;
        String brief = idea.getText().isBlank() ? "[describe the design above]" : idea.getText();
        prompt.setText(builder.build(brief, (PromptBuilder.Style) style.getSelectedItem(),
                (PromptBuilder.Palette) palette.getSelectedItem(), text.getText(), shirtColourName()));
        prompt.setCaretPosition(0);
        updatingPrompt = false;
    }

    private void startGeneration() {
        if (idea.getText().isBlank() && !promptEdited) {
            showStatus("Describe the design first.", true);
            return;
        }
        String finalPrompt = prompt.getText();
        generate.setEnabled(false);
        use.setEnabled(false);
        progress.setVisible(true);
        switchFree.setVisible(false);
        status.setToolTipText(null);
        showStatus("Generating – this usually takes 10–30 seconds…", false);
        new SwingWorker<BufferedImage, Void>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                return generatorFactory.get().generate(finalPrompt);
            }

            @Override
            protected void done() {
                generate.setEnabled(true);
                generate.setText("Generate again");
                progress.setVisible(false);
                try {
                    result = get();
                    int box = 370;
                    double s = Math.min((double) box / result.getWidth(), (double) box / result.getHeight());
                    preview.setText(null);
                    preview.setIcon(new ImageIcon(result.getScaledInstance(Math.max(1, (int) (result.getWidth() * s)),
                            Math.max(1, (int) (result.getHeight() * s)), Image.SCALE_SMOOTH)));
                    use.setEnabled(true);
                    showStatus("Done! Click “Use on the shirt” or generate again.", false);
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (cause instanceof GenerationException ge) {
                        showStatus(ge.getMessage(), true);
                        status.setToolTipText(ge.getDetails() == null ? null
                                : "<html><div style='width:420px'>" + ge.getDetails().replace("<", "&lt;") + "</div></html>");
                        switchFree.setVisible(ge.suggestsOtherProvider()
                                && ImageGenerators.provider(settings) != AiProvider.FREE);
                    } else {
                        showStatus("Something went wrong: " + cause, true);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void useResult() {
        if (result == null) {
            return;
        }
        boolean oneInk = palette.getSelectedItem() == PromptBuilder.Palette.ONE;
        String name = "ai-" + idea.getText().trim().replaceAll("[^A-Za-z0-9]+", "-").toLowerCase();
        if (name.length() > 30) {
            name = name.substring(0, 30);
        }
        dispose();
        uploader.addGenerated(result, name, selection.getActiveArea(), oneInk);
    }
}
