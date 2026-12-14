package com.clothcraft.ui;

import com.clothcraft.command.EditStickerCommand;
import com.clothcraft.model.TextSticker;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Edits a text layer right where it is: a small panel opens next to the text, and every
 * key press shows up on the shirt at once. Enter starts a new line, Ctrl+Enter (or Done)
 * keeps the change as one undo step, Esc puts the old text back.
 * <p>
 * Urdu / Arabic: the box switches to right-to-left as soon as such letters are typed,
 * and the font list has Nastaliq, Naskh, Kufi and Ruqaa calligraphy styles.
 */
public class TextEditPopup extends JDialog {

    private final DesignController controller;
    private final TextSticker text;
    private final Runnable onCancelNew;
    private final javax.swing.JTextPane area = new javax.swing.JTextPane();
    private final javax.swing.undo.UndoManager typingUndo = new javax.swing.undo.UndoManager();
    /** Own attribute names in the text box: size, colour and boldness of single words. */
    private static final String RUN_SIZE = "cc.size", RUN_RGB = "cc.rgb", RUN_BOLD = "cc.bold";
    private static final int[] WORD_COLOURS = {0xFFFFFF, 0x1E1E1E, 0xC62828, 0xF5C518, 0x1F4FA8, 0x2E7D32, 0x8B5CF6, 0xEC4899};
    private final java.util.List<com.clothcraft.model.TextRun> oldRuns;
    private final JComboBox<Fonts.Choice> font = new JComboBox<>(Fonts.choices().toArray(new Fonts.Choice[0]));
    private final FlatButton bold = toggle("B", "Bold");
    private final FlatButton italic = toggle("I", "Italic");
    private final FlatButton caps = toggle("AA", "Capital letters");
    private final FlatButton left = toggle("Left", "Align left");
    private final FlatButton centre = toggle("Centre", "Align centre");
    private final FlatButton right = toggle("Right", "Align right");
    private final JSpinner spacing = new JSpinner(new SpinnerNumberModel(1.0, 0.6, 2.5, 0.1));
    private final JLabel error = new JLabel(" ");

    // the text layer as it was, put back for Esc and before the final command
    private final String oldText, oldFont;
    private final boolean oldBold, oldItalic, oldCaps;
    private final int oldAlign;
    private final double oldSpacing;

    private boolean isBold, isItalic, isCaps;
    private int align;
    private boolean finished;

    /**
     * @param onCancelNew run when a text that was just added is cancelled (removes it again), or null
     */
    public TextEditPopup(Window owner, DesignController controller, TextSticker text, Point screen, Runnable onCancelNew) {
        super(owner, "Edit text", ModalityType.MODELESS);
        this.controller = controller;
        this.text = text;
        this.onCancelNew = onCancelNew;
        oldText = text.getText();
        oldFont = text.getFontName();
        oldBold = text.isBold();
        oldItalic = text.isItalic();
        oldCaps = text.isUpperCase();
        oldAlign = text.getAlign();
        oldSpacing = text.getLineSpacing();
        oldRuns = new java.util.ArrayList<>(text.getRuns());
        isBold = oldBold;
        isItalic = oldItalic;
        isCaps = oldCaps;
        align = oldAlign;

        setUndecorated(true);
        area.setText(oldText);
        loadRuns(oldRuns);
        area.setBackground(Theme.CARD);
        area.setForeground(Theme.TEXT);
        area.setCaretColor(Theme.TEXT);
        area.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        font.setSelectedItem(Fonts.choiceFor(oldFont));
        Theme.styleCombo(font);
        font.setMaximumRowCount(18);
        spacing.setValue(oldSpacing);
        spacing.setToolTipText("Line spacing");

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        tools.setOpaque(false);
        for (FlatButton b : new FlatButton[]{bold, italic, caps, left, centre, right}) {
            tools.add(b);
        }
        // single words: select them in the box (or put the cursor in a word), then use these
        JPanel words = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
        words.setOpaque(false);
        words.add(Theme.muted("Selected word:"));
        FlatButton bigger = toggle("A+", "Selected words bigger");
        FlatButton smaller = toggle("A−", "Selected words smaller");
        FlatButton wordBold = toggle("B", "Selected words bold");
        bigger.addActionListener(e -> styleSelection(1.25, null, null, false));
        smaller.addActionListener(e -> styleSelection(1 / 1.25, null, null, false));
        wordBold.addActionListener(e -> styleSelection(1, null, Boolean.TRUE, false));
        words.add(bigger);
        words.add(smaller);
        words.add(wordBold);
        for (int rgb : WORD_COLOURS) {
            SwatchButton sw = new SwatchButton(new Color(rgb), String.format("Selected words in #%06X", rgb));
            sw.setPreferredSize(new Dimension(22, 22));
            sw.addActionListener(e -> styleSelection(1, rgb, null, false));
            words.add(sw);
        }
        FlatButton plain = toggle("Plain", "Selected words like the rest again");
        plain.addActionListener(e -> styleSelection(1, null, null, true));
        words.add(plain);

        JLabel sp = Theme.muted("Lines");
        tools.add(sp);
        spacing.setPreferredSize(new Dimension(58, 26));
        tools.add(spacing);

        FlatButton done = new FlatButton("Done", FlatButton.Style.ACCENT);
        done.setToolTipText("Keep the change (Ctrl+Enter)");
        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        cancel.setToolTipText("Put the old text back (Esc)");
        done.addActionListener(e -> finish(true));
        cancel.addActionListener(e -> finish(false));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.setOpaque(false);
        error.setForeground(new Color(0xF87171));
        error.setFont(Theme.SMALL);
        buttons.add(error);
        buttons.add(cancel);
        buttons.add(done);

        JLabel hint = Theme.muted("Enter = new line · Ctrl+Z / Ctrl+Y = undo / redo typing · Ctrl+Enter = done · Esc = cancel");
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.setOpaque(false);
        top.add(font, BorderLayout.NORTH);
        top.add(tools, BorderLayout.CENTER);
        top.add(words, BorderLayout.SOUTH);
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER_STRONG));
        scroll.setPreferredSize(new Dimension(400, 170));
        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        south.add(hint, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);

        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.ACCENT, 1),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        content.add(top, BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);

        bold.addActionListener(e -> { isBold = !isBold; preview(); });
        italic.addActionListener(e -> { isItalic = !isItalic; preview(); });
        caps.addActionListener(e -> { isCaps = !isCaps; preview(); });
        left.addActionListener(e -> { align = TextSticker.ALIGN_LEFT; preview(); });
        centre.addActionListener(e -> { align = TextSticker.ALIGN_CENTER; preview(); });
        right.addActionListener(e -> { align = TextSticker.ALIGN_RIGHT; preview(); });
        spacing.addChangeListener(e -> preview());
        font.addActionListener(e -> preview());
        area.getDocument().addUndoableEditListener(typingUndo);
        bindFocused(area, KeyStroke.getKeyStroke(KeyEvent.VK_Z, KeyEvent.CTRL_DOWN_MASK), () -> {
            if (typingUndo.canUndo()) {
                typingUndo.undo();
            }
        });
        bindFocused(area, KeyStroke.getKeyStroke(KeyEvent.VK_Y, KeyEvent.CTRL_DOWN_MASK), () -> {
            if (typingUndo.canRedo()) {
                typingUndo.redo();
            }
        });
        area.getDocument().addDocumentListener(new DocumentListener() {
            // the text box may not be changed while it reports a change: preview just after it
            public void insertUpdate(DocumentEvent e) {
                javax.swing.SwingUtilities.invokeLater(TextEditPopup.this::preview);
            }

            public void removeUpdate(DocumentEvent e) {
                javax.swing.SwingUtilities.invokeLater(TextEditPopup.this::preview);
            }

            public void changedUpdate(DocumentEvent e) {
                javax.swing.SwingUtilities.invokeLater(TextEditPopup.this::preview); // a word got another style
            }
        });
        bind(area, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.CTRL_DOWN_MASK), () -> finish(true));
        bind(getRootPane(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), () -> finish(false));
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowDeactivated(WindowEvent e) {
                // clicking elsewhere keeps what was typed
                if (!finished && isDisplayable() && !font.isPopupVisible()) {
                    finish(true);
                }
            }
        });

        preview();
        pack();
        place(screen);
    }

    /** Opens the editor for a text layer at the given point on the screen. */
    public static void open(java.awt.Component near, DesignController controller, TextSticker text, Point screen,
                            Runnable onCancelNew) {
        Window owner = javax.swing.SwingUtilities.getWindowAncestor(near);
        TextEditPopup p = new TextEditPopup(owner, controller, text, screen, onCancelNew);
        p.setVisible(true);
        p.area.requestFocusInWindow();
        p.area.selectAll();
    }

    /** Next to the text, but always fully on the screen. */
    private void place(Point screen) {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        Rectangle bounds = gc == null ? new Rectangle(0, 0, 1920, 1080) : gc.getBounds();
        int x = Math.max(bounds.x + 4, Math.min(screen.x + 16, bounds.x + bounds.width - getWidth() - 4));
        int y = Math.max(bounds.y + 4, Math.min(screen.y + 16, bounds.y + bounds.height - getHeight() - 4));
        setLocation(x, y);
    }

    /** Shows the current input on the shirt straight away (not an undo step yet). */
    private void preview() {
        if (finished) {
            return;
        }
        left.setActive(align == TextSticker.ALIGN_LEFT);
        centre.setActive(align == TextSticker.ALIGN_CENTER);
        right.setActive(align == TextSticker.ALIGN_RIGHT);
        bold.setActive(isBold);
        italic.setActive(isItalic);
        caps.setActive(isCaps);
        String typed = area.getText();
        boolean rtl = java.text.Bidi.requiresBidi(typed.toCharArray(), 0, typed.length());
        ComponentOrientation o = rtl ? ComponentOrientation.RIGHT_TO_LEFT : ComponentOrientation.LEFT_TO_RIGHT;
        if (area.getComponentOrientation() != o) {
            area.setComponentOrientation(o);
        }
        Fonts.Choice c = (Fonts.Choice) font.getSelectedItem();
        String family = c == null ? null : c.family();
        Font boxFont = family == null ? Theme.BASE.deriveFont(Font.BOLD, 16f) : Fonts.font(family, Font.PLAIN, Fonts.isArabicScript(family) ? 17f : 20f);
        if (!boxFont.equals(area.getFont())) {
            area.setFont(boxFont);
        }
        try {
            apply(typed, family, isBold, isItalic, isCaps, align, ((Number) spacing.getValue()).doubleValue(), runsFromBox());
            error.setText(" ");
        } catch (IllegalArgumentException ex) {
            error.setText(ex.getMessage());
            return;
        }
        controller.getModel().fireDesignChanged();
    }

    private void apply(String t, String family, boolean b, boolean i, boolean caps, int a, double sp,
                       java.util.List<com.clothcraft.model.TextRun> runs) {
        text.setText(t);
        text.setRuns(runs);
        text.setStyle(family, b, i, caps);
        text.setAlign(a);
        text.setLineSpacing(sp);
    }

    /** Done: the change becomes one undo step. Cancel: the old text is put back. */
    private void finish(boolean keep) {
        if (finished) {
            return;
        }
        String typed = area.getText();
        Fonts.Choice c = (Fonts.Choice) font.getSelectedItem();
        String family = c == null ? null : c.family();
        double sp = ((Number) spacing.getValue()).doubleValue();
        boolean valid = !typed.isBlank() && typed.strip().length() <= TextSticker.MAX_LENGTH
                && typed.strip().split("\\n", -1).length <= TextSticker.MAX_LINES;
        finished = true;
        java.util.List<com.clothcraft.model.TextRun> runs = runsFromBox();
        apply(oldText, oldFont, oldBold, oldItalic, oldCaps, oldAlign, oldSpacing, oldRuns);
        controller.getModel().fireDesignChanged();
        dispose();
        if (keep && valid) {
            boolean same = typed.strip().equals(oldText) && java.util.Objects.equals(family, oldFont) && isBold == oldBold
                    && isItalic == oldItalic && isCaps == oldCaps && align == oldAlign && Math.abs(sp - oldSpacing) < 1e-9
                    && runs.equals(oldRuns);
            if (!same) {
                controller.execute(EditStickerCommand.editText(controller.getModel(), text, typed, family,
                        isBold, isItalic, isCaps, align, sp, runs));
            }
        } else if (onCancelNew != null && (!keep || typed.isBlank())) {
            onCancelNew.run();
        }
    }

    // ------------------------------------------------------------------ single words

    /** Puts the styled parts of the text layer into the text box (bigger / coloured / bold words). */
    private void loadRuns(java.util.List<com.clothcraft.model.TextRun> runs) {
        javax.swing.text.StyledDocument doc = area.getStyledDocument();
        for (com.clothcraft.model.TextRun r : runs) {
            int end = Math.min(r.end(), doc.getLength());
            if (r.start() < end) {
                doc.setCharacterAttributes(r.start(), end - r.start(), style(r.size(), r.rgb(), r.bold()), false);
            }
        }
    }

    private javax.swing.text.SimpleAttributeSet style(double size, Integer rgb, boolean bold) {
        javax.swing.text.SimpleAttributeSet a = new javax.swing.text.SimpleAttributeSet();
        a.addAttribute(RUN_SIZE, size);
        if (rgb != null) {
            a.addAttribute(RUN_RGB, rgb);
            javax.swing.text.StyleConstants.setForeground(a, new Color(rgb));
        } else {
            javax.swing.text.StyleConstants.setForeground(a, Theme.TEXT);
        }
        a.addAttribute(RUN_BOLD, bold);
        javax.swing.text.StyleConstants.setBold(a, bold);
        javax.swing.text.StyleConstants.setFontSize(a, (int) Math.round(area.getFont().getSize2D() * size));
        return a;
    }

    /**
     * Changes the selected words (or the word under the cursor): size × factor, a colour,
     * bold on / off, or everything back to plain.
     */
    private void styleSelection(double factor, Integer rgb, Boolean toggleBold, boolean plain) {
        int from = Math.min(area.getSelectionStart(), area.getSelectionEnd());
        int to = Math.max(area.getSelectionStart(), area.getSelectionEnd());
        try {
            if (from == to) {
                from = javax.swing.text.Utilities.getWordStart(area, Math.max(0, Math.min(from, area.getDocument().getLength() - 1)));
                to = javax.swing.text.Utilities.getWordEnd(area, Math.max(0, Math.min(from, area.getDocument().getLength() - 1)));
            }
        } catch (javax.swing.text.BadLocationException e) {
            return;
        }
        if (from >= to) {
            return;
        }
        javax.swing.text.StyledDocument doc = area.getStyledDocument();
        javax.swing.undo.CompoundEdit edit = new javax.swing.undo.CompoundEdit();
        javax.swing.event.UndoableEditListener collect = ev -> edit.addEdit(ev.getEdit());
        doc.removeUndoableEditListener(typingUndo);
        doc.addUndoableEditListener(collect);
        for (int i = from; i < to; i++) {
            javax.swing.text.AttributeSet cur = doc.getCharacterElement(i).getAttributes();
            double size = cur.getAttribute(RUN_SIZE) instanceof Double d ? d : 1.0;
            Integer colour = cur.getAttribute(RUN_RGB) instanceof Integer c ? c : null;
            boolean bold = cur.getAttribute(RUN_BOLD) instanceof Boolean b && b;
            if (plain) {
                size = 1;
                colour = null;
                bold = false;
            } else {
                size = Math.max(0.25, Math.min(4, size * factor));
                if (rgb != null) {
                    colour = rgb;
                }
                if (toggleBold != null) {
                    bold = !bold;
                }
            }
            doc.setCharacterAttributes(i, 1, style(size, colour, bold), true);
        }
        doc.removeUndoableEditListener(collect);
        edit.end();
        doc.addUndoableEditListener(typingUndo);
        typingUndo.addEdit(edit); // one Ctrl+Z undoes the whole change
        area.requestFocusInWindow();
        area.select(from, to);
        preview();
    }

    /** Reads the styled words back from the text box (positions in the stripped text). */
    private java.util.List<com.clothcraft.model.TextRun> runsFromBox() {
        javax.swing.text.StyledDocument doc = area.getStyledDocument();
        String raw = area.getText();
        int lead = raw.length() - raw.stripLeading().length(); // the text layer drops leading spaces
        java.util.List<com.clothcraft.model.TextRun> runs = new java.util.ArrayList<>();
        int start = -1;
        double size = 1;
        Integer rgb = null;
        boolean bold = false;
        for (int i = 0; i <= doc.getLength(); i++) {
            double s = 1;
            Integer c = null;
            boolean b = false;
            if (i < doc.getLength()) {
                javax.swing.text.AttributeSet a = doc.getCharacterElement(i).getAttributes();
                s = a.getAttribute(RUN_SIZE) instanceof Double d ? d : 1.0;
                c = a.getAttribute(RUN_RGB) instanceof Integer x ? x : null;
                b = a.getAttribute(RUN_BOLD) instanceof Boolean y && y;
            }
            boolean same = start >= 0 && Math.abs(s - size) < 1e-9 && java.util.Objects.equals(c, rgb) && b == bold;
            if (!same) {
                if (start >= 0 && (Math.abs(size - 1) > 1e-9 || rgb != null || bold) && i - lead > Math.max(0, start - lead)) {
                    runs.add(new com.clothcraft.model.TextRun(Math.max(0, start - lead), i - lead, size, rgb, bold));
                }
                start = i;
                size = s;
                rgb = c;
                bold = b;
            }
        }
        return runs;
    }

    private static void bindFocused(JComponent c, KeyStroke key, Runnable action) {
        c.getInputMap(JComponent.WHEN_FOCUSED).put(key, "cc-" + key);
        c.getActionMap().put("cc-" + key, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    private static FlatButton toggle(String label, String tip) {
        FlatButton b = new FlatButton(label, FlatButton.Style.DARK);
        b.setToolTipText(tip);
        b.setFont(Theme.SMALL.deriveFont(Font.BOLD));
        b.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        return b;
    }

    private static void bind(JComponent c, KeyStroke key, Runnable action) {
        c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, key.toString());
        c.getActionMap().put(key.toString(), new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }
}
