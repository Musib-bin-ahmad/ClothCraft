package com.clothcraft.ui;

import com.clothcraft.ai.AiProvider;
import com.clothcraft.ai.GeminiImageGenerator;
import com.clothcraft.ai.PollinationsImageGenerator;
import com.clothcraft.persistence.AppSettings;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.IOException;
import java.net.URI;

/** Chooses the AI image service (free Pollinations or Google Gemini) and its key and model. */
public class AiSettingsDialog extends JDialog {

    public static final String KEY_PAGE = "https://aistudio.google.com/apikey";
    public static final String BILLING_PAGE = "https://aistudio.google.com/usage";

    private boolean saved;

    public AiSettingsDialog(Window owner, AppSettings settings) {
        super(owner, "AI settings", ModalityType.APPLICATION_MODAL);
        JComboBox<AiProvider> provider = new JComboBox<>(AiProvider.values());
        provider.setSelectedItem(AiProvider.parse(settings.getProvider()));
        Theme.styleCombo(provider);

        // ------------------------------------------------ free service
        JPasswordField freeKey = new JPasswordField(settings.getFreeApiKey(), 30);
        JComboBox<String> freeModel = new JComboBox<>(PollinationsImageGenerator.MODELS.toArray(new String[0]));
        freeModel.setEditable(true);
        freeModel.setSelectedItem(settings.getFreeModel().isBlank() ? PollinationsImageGenerator.DEFAULT_MODEL
                : settings.getFreeModel());
        Theme.styleCombo(freeModel);
        JPanel freeForm = form();
        GridBagConstraints c = constraints();
        row(freeForm, c, 0, "Pollinations key:", freeKey);
        row(freeForm, c, 1, "Model:", freeModel);
        FlatButton freeLink = new FlatButton("Get your key at enter.pollinations.ai ↗", FlatButton.Style.LINK);
        freeLink.addActionListener(e -> openBrowser(PollinationsImageGenerator.KEY_PAGE));
        JPanel freeCard = card(freeForm, freeLink, Theme.muted("<html>Sign in at enter.pollinations.ai (e.g. with GitHub), create a key (sk_…) and paste it here.<br>"
                + "Without a key the old public address is tried, but it often refuses now.<br>"
                + "Your description is sent to pollinations.ai, an open-source service.</html>"));

        // ------------------------------------------------ Gemini
        JPasswordField key = new JPasswordField(settings.getApiKey(), 30);
        JCheckBox show = new JCheckBox("Show keys");
        show.setOpaque(false);
        show.setForeground(Theme.TEXT);
        show.addActionListener(e -> {
            char echo = show.isSelected() ? (char) 0 : '•';
            key.setEchoChar(echo);
            freeKey.setEchoChar(echo);
        });
        JComboBox<String> model = new JComboBox<>(GeminiImageGenerator.MODELS.toArray(new String[0]));
        model.setEditable(true);
        model.setSelectedItem(settings.getModel().isBlank() ? GeminiImageGenerator.DEFAULT_MODEL : settings.getModel());
        Theme.styleCombo(model);
        JTextField endpoint = new JTextField(settings.getEndpoint().isBlank()
                ? GeminiImageGenerator.DEFAULT_ENDPOINT : settings.getEndpoint(), 30);
        JPanel geminiForm = form();
        c = constraints();
        row(geminiForm, c, 0, "Gemini API key:", key);
        row(geminiForm, c, 1, "Image model:", model);
        row(geminiForm, c, 2, "API address:", endpoint);
        FlatButton getKey = new FlatButton("Get an API key ↗", FlatButton.Style.LINK);
        getKey.addActionListener(e -> openBrowser(KEY_PAGE));
        FlatButton billing = new FlatButton("Turn on billing ↗", FlatButton.Style.LINK);
        billing.addActionListener(e -> openBrowser(BILLING_PAGE));
        JPanel geminiCard = card(geminiForm, links(getKey, billing), Theme.muted("<html>Google gives <b>no free quota for image models</b> "
                + "(the error says “limit: 0”).<br>Turn on billing in Google AI Studio first – each picture then costs a few cents.<br>"
                + "The key is saved as plain text in your user folder (.clothcraft/settings.properties).</html>"));

        CardLayout cards = new CardLayout();
        JPanel cardPanel = new JPanel(cards);
        cardPanel.setOpaque(false);
        cardPanel.add(freeCard, AiProvider.FREE.name());
        cardPanel.add(geminiCard, AiProvider.GEMINI.name());
        Runnable showCard = () -> cards.show(cardPanel, ((AiProvider) provider.getSelectedItem()).name());
        provider.addActionListener(e -> showCard.run());
        showCard.run();

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel use = new JLabel("Image service:");
        use.setForeground(Theme.TEXT);
        top.add(use, BorderLayout.WEST);
        top.add(provider, BorderLayout.CENTER);
        top.add(show, BorderLayout.EAST);

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        FlatButton save = new FlatButton("Save", FlatButton.Style.ACCENT);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> {
            settings.setProvider(((AiProvider) provider.getSelectedItem()).name());
            settings.setFreeApiKey(new String(freeKey.getPassword()));
            settings.setFreeModel(String.valueOf(freeModel.getSelectedItem()));
            settings.setApiKey(new String(key.getPassword()));
            settings.setModel(String.valueOf(model.getSelectedItem()));
            String ep = endpoint.getText().trim();
            settings.setEndpoint(ep.equals(GeminiImageGenerator.DEFAULT_ENDPOINT) ? "" : ep);
            try {
                settings.save();
                saved = true;
                Toast.show(owner, "AI settings saved");
                dispose();
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Cannot save", JOptionPane.ERROR_MESSAGE);
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(save);

        JPanel middle = new JPanel(new BorderLayout(0, 12));
        middle.setOpaque(false);
        middle.add(top, BorderLayout.NORTH);
        middle.add(cardPanel, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        JLabel title = new JLabel("AI image service", Icons.sparkle(20, Theme.ACCENT_TEXT), JLabel.LEADING);
        title.setFont(Theme.SECTION.deriveFont(16f));
        title.setForeground(Theme.TEXT);
        content.add(title, BorderLayout.NORTH);
        content.add(middle, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setLocationRelativeTo(owner);
    }

    /** True if the user clicked Save. */
    public boolean wasSaved() {
        return saved;
    }

    private static JPanel form() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        return p;
    }

    private static GridBagConstraints constraints() {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(5, 4, 5, 4);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        return c;
    }

    private static JPanel links(JComponent... items) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        for (JComponent i : items) {
            p.add(i);
        }
        return p;
    }

    private static JPanel card(JPanel form, JComponent link, JLabel info) {
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(link instanceof JPanel ? link : links(link), BorderLayout.NORTH);
        south.add(info, BorderLayout.CENTER);
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(Theme.CARD);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 12, 12, 12)));
        card.add(form, BorderLayout.NORTH);
        card.add(south, BorderLayout.CENTER);
        return card;
    }

    private static void row(JPanel form, GridBagConstraints c, int row, String label, java.awt.Component field) {
        c.gridx = 0;
        c.gridy = row;
        c.weightx = 0;
        JLabel l = new JLabel(label);
        l.setForeground(Theme.TEXT);
        form.add(l, c);
        c.gridx = 1;
        c.weightx = 1;
        form.add(field, c);
    }

    static void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                return;
            }
        } catch (IOException | RuntimeException e) {
            // fall through: show the address instead
        }
        JOptionPane.showMessageDialog(null, "Open this address in your browser:\n" + url);
    }
}
