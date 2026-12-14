package com.clothcraft.ui;

import com.clothcraft.command.AddStickerCommand;
import com.clothcraft.command.EditStickerCommand;
import com.clothcraft.command.RemoveStickerCommand;
import com.clothcraft.command.ReorderStickerCommand;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import java.awt.Component;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Everything you can do with a print, in one place, so the editor, the 3D view, the Edit
 * menu and the right-click menus all behave the same:
 * copy, cut, paste, duplicate, delete, bring forward / send backward, remove background,
 * make one ink colour and design ideas.
 * <p>
 * Copy puts the print on the system clipboard as a picture too, so it can be pasted into
 * other programs. Paste takes, in this order: a print copied in ClothCraft, an image file
 * copied in Explorer / Finder, a picture copied from a browser or a screenshot, or text
 * (which becomes a text layer).
 */
public class PrintActions implements ClipboardOwner {

    private final DesignController controller;
    private final SelectionModel selection;
    private final ImageUploader uploader;
    private final Component parent;
    private Runnable openAi = () -> { };
    private Runnable openText = () -> { };

    private Sticker copied;
    private boolean ownClipboard;

    public PrintActions(DesignController controller, SelectionModel selection, ImageUploader uploader, Component parent) {
        this.controller = controller;
        this.selection = selection;
        this.uploader = uploader;
        this.parent = parent;
    }

    public void setOpenAi(Runnable openAi) {
        this.openAi = openAi;
    }

    public void setOpenText(Runnable openText) {
        this.openText = openText;
    }

    public void openAiDialog() {
        openAi.run();
    }

    // ------------------------------------------------------------------ clipboard

    public void copy() {
        Sticker s = selection.getSelected();
        if (s == null) {
            Toast.show(parent, "Select a print first");
            return;
        }
        copied = s.copy();
        BufferedImage image = StickerImages.imageFor(s);
        try {
            Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
            clipboard.setContents(new ImageTransfer(image), this);
            ownClipboard = true;
        } catch (RuntimeException e) {
            ownClipboard = false; // no system clipboard (rare): copy inside ClothCraft only
        }
        Toast.show(parent, "Copied  ·  Ctrl+V to paste");
    }

    public void cut() {
        if (selection.getSelected() != null) {
            copy();
            delete();
        }
    }

    /** Pastes a ClothCraft print, an image file, a picture or text onto the active print area. */
    public void paste() {
        PrintArea area = selection.getActiveArea();
        if (ownClipboard && copied != null) {
            pasteCopied(area);
            return;
        }
        Transferable t;
        try {
            t = Toolkit.getDefaultToolkit().getSystemClipboard().getContents(null);
        } catch (RuntimeException e) {
            t = null;
        }
        try {
            if (t != null && t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                @SuppressWarnings("unchecked")
                List<File> files = (List<File>) t.getTransferData(DataFlavor.javaFileListFlavor);
                for (File f : files) {
                    String n = f.getName().toLowerCase(Locale.ROOT);
                    if (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".gif") || n.endsWith(".bmp")
                            || n.endsWith(".svg")) {
                        uploader.upload(f, area);
                        return;
                    }
                }
            }
            if (t != null && t.isDataFlavorSupported(DataFlavor.imageFlavor)) {
                Image img = (Image) t.getTransferData(DataFlavor.imageFlavor);
                uploader.uploadImage(toBuffered(img), "pasted", area);
                return;
            }
            if (t != null && t.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                String[] lines = ((String) t.getTransferData(DataFlavor.stringFlavor)).strip().split("\\R");
                String text = String.join("\n", java.util.Arrays.copyOf(lines, Math.min(lines.length, TextSticker.MAX_LINES)));
                if (!text.isBlank()) {
                    if (text.length() > TextSticker.MAX_LENGTH) {
                        text = text.substring(0, TextSticker.MAX_LENGTH).strip();
                    }
                    TextSticker sticker = new TextSticker(text, area, Theme.contrastInk(controller.getModel().getShirt().getColorRgb()));
                    add(sticker, "Text pasted");
                    return;
                }
            }
        } catch (UnsupportedFlavorException | java.io.IOException | RuntimeException e) {
            // fall through to the copied print, if any
        }
        if (copied != null) {
            pasteCopied(area);
        } else {
            Toast.show(parent, "Nothing to paste – copy a print, a picture or an image file first");
        }
    }

    private void pasteCopied(PrintArea area) {
        Sticker c = copied;
        boolean sameArea = c.getArea() == area;
        double x = sameArea ? c.getX() + 12 : area.defaultX();
        double y = sameArea ? c.getY() + 12 : area.defaultY();
        add(withPlace(c, area, x, y), "Pasted onto the " + area.getDisplayName().toLowerCase());
        copied = withPlace(c, area, x, y); // the next paste goes a bit further
    }

    public void duplicate() {
        Sticker s = selection.getSelected();
        if (s == null) {
            Toast.show(parent, "Select a print first");
            return;
        }
        add(withPlace(s, s.getArea(), s.getX() + 12, s.getY() + 12), "Duplicated");
    }

    /** A copy of the print on another area / position (keeps size, ink and font). */
    private static Sticker withPlace(Sticker s, PrintArea area, double x, double y) {
        return s.placedAt(area, x, y, s.getScale());
    }

    private void add(Sticker s, String message) {
        if (controller.execute(new AddStickerCommand(controller.getModel(), s))) {
            selection.setSelected(s);
            Toast.show(parent, message);
        }
    }

    @Override
    public void lostOwnership(Clipboard clipboard, Transferable contents) {
        ownClipboard = false; // something else was copied in another program
    }

    // ------------------------------------------------------------------ other actions

    public void delete() {
        Sticker s = selection.getSelected();
        if (s != null) {
            selection.setSelected(null);
            controller.execute(new RemoveStickerCommand(controller.getModel(), s));
            Toast.show(parent, "Deleted  ·  Ctrl+Z to undo");
        }
    }

    public void bringForward() {
        move(+1);
    }

    public void sendBackward() {
        move(-1);
    }

    private void move(int delta) {
        Sticker s = selection.getSelected();
        if (s != null) {
            int i = controller.getModel().getShirt().getStickers().indexOf(s);
            controller.execute(new ReorderStickerCommand(controller.getModel(), s, i + delta));
        }
    }

    public void removeBackground() {
        Sticker s = selection.getSelected();
        if (s != null && !(s instanceof TextSticker)) {
            uploader.editExisting(s);
        }
    }

    /** "Convert to vector": traces an image print into sharp outlines (see {@link VectorizeDialog}). */
    public void vectorize() {
        Sticker s = selection.getSelected();
        if (s == null || s instanceof TextSticker) {
            Toast.show(parent, "Select an image print first");
            return;
        }
        if (ImageLoader.isVector(s.getImagePath())) {
            Toast.show(parent, "This print is already a vector");
            return;
        }
        BufferedImage img = ImageLoader.loadOrNull(s.getImagePath());
        if (img == null) {
            controller.showError("Cannot convert", "The image file of this print cannot be read.");
            return;
        }
        new VectorizeDialog(javax.swing.SwingUtilities.getWindowAncestor(parent), controller, selection, s, img).setVisible(true);
    }

    public void makeOneInk() {
        Sticker s = selection.getSelected();
        if (s != null && s.getTintRgb() == null && !(s instanceof TextSticker)) {
            uploader.makeOneInk(s);
        }
    }

    // ------------------------------------------------------------------ arrange (rotate, mirror, centre, fit)

    /** Rotates the selected print by the given degrees (clockwise). */
    public void rotate(double degrees) {
        edit(s -> EditStickerCommand.rotate(controller.getModel(), s, degrees));
    }

    /** Sets the rotation of the selected print. */
    public void setRotation(double degrees) {
        edit(s -> EditStickerCommand.setRotation(controller.getModel(), s, degrees));
    }

    public void mirror() {
        edit(s -> EditStickerCommand.flipHorizontal(controller.getModel(), s));
    }

    public void flipVertical() {
        edit(s -> EditStickerCommand.flipVertical(controller.getModel(), s));
    }

    /** Centres the print left-right and puts it at the usual height of its piece. */
    public void centre() {
        Sticker s = selection.getSelected();
        if (s != null) {
            controller.execute(new EditStickerCommand(controller.getModel(), s, "Centre",
                    p -> p.setPosition(p.getArea().defaultX(), p.getArea().defaultY())));
        }
    }

    public void centreHorizontally() {
        edit(s -> EditStickerCommand.centreHorizontally(controller.getModel(), s));
    }

    /** Makes the print as big as its print area allows. */
    public void fit() {
        Sticker s = selection.getSelected();
        if (s == null) {
            return;
        }
        java.awt.geom.Rectangle2D b = ShirtPainter.stickerBounds(s);
        double w1 = b.getWidth() / s.getScale(), h1 = b.getHeight() / s.getScale();
        controller.execute(EditStickerCommand.fit(controller.getModel(), s, w1, h1));
    }

    /** Text effects: outline colour (null = none). */
    public void setTextOutline(Integer rgb) {
        if (selection.getSelected() instanceof TextSticker t) {
            controller.execute(new EditStickerCommand(controller.getModel(), t, rgb == null ? "Remove outline" : "Text outline",
                    p -> ((TextSticker) p).setOutlineRgb(rgb)));
        }
    }

    /** Text effects: bends the text into an arch or makes it straight again. */
    public void toggleArch() {
        if (selection.getSelected() instanceof TextSticker t) {
            controller.execute(new EditStickerCommand(controller.getModel(), t, t.isArched() ? "Straight text" : "Arched text",
                    p -> ((TextSticker) p).setArched(!((TextSticker) p).isArched())));
        }
    }

    private void edit(java.util.function.Function<Sticker, EditStickerCommand> make) {
        Sticker s = selection.getSelected();
        if (s != null) {
            controller.execute(make.apply(s));
        }
    }

    // ------------------------------------------------------------------ text

    /** Edits a text layer in place (opens the small editor next to the given screen point). */
    public void editText(TextSticker t, java.awt.Point screen) {
        selection.setSelected(t);
        TextEditPopup.open(parent, controller, t, screen == null ? centreOfParent() : screen, null);
    }

    /** Adds a new text layer on the active piece and opens the editor straight away. */
    public void addTextInPlace() {
        PrintArea area = selection.getActiveArea();
        TextSticker t = new TextSticker("YOUR TEXT", area, Theme.contrastInk(controller.getModel().getShirt().getColorRgb()));
        if (!controller.execute(new AddStickerCommand(controller.getModel(), t))) {
            return;
        }
        selection.setSelected(t);
        TextEditPopup.open(parent, controller, t, centreOfParent(), () -> {
            if (controller.getModel().getShirt().getStickers().contains(t)) {
                selection.setSelected(null);
                controller.undo();
            }
        });
    }

    private java.awt.Point centreOfParent() {
        java.awt.Point p = parent.isShowing() ? parent.getLocationOnScreen() : new java.awt.Point(100, 100);
        return new java.awt.Point(p.x + parent.getWidth() / 3, p.y + parent.getHeight() / 3);
    }

    /** Shows automatic design ideas for the selected print (or the top one). */
    public void designIdeas() {
        Sticker s = selection.getSelected();
        List<Sticker> all = controller.getModel().getShirt().getStickers();
        if (s == null && !all.isEmpty()) {
            s = all.get(all.size() - 1);
        }
        if (s == null) {
            Toast.show(parent, "Add a graphic first – then you get design ideas for it");
            return;
        }
        new DesignIdeasDialog(javax.swing.SwingUtilities.getWindowAncestor(parent), controller, selection, s).setVisible(true);
    }

    // ------------------------------------------------------------------ right-click menu

    /** The right-click menu for a print (or for empty space if {@code s} is null). */
    public JPopupMenu menuFor(Sticker s) {
        JPopupMenu menu = new JPopupMenu();
        if (s != null) {
            selection.setSelected(s);
            item(menu, "Copy", "control C", this::copy);
            item(menu, "Cut", "control X", this::cut);
            item(menu, "Paste", "control V", this::paste);
            item(menu, "Duplicate", "control D", this::duplicate);
            if (s instanceof TextSticker t) {
                item(menu, "Edit text…", null, () -> editText(t, java.awt.MouseInfo.getPointerInfo() == null ? null
                        : java.awt.MouseInfo.getPointerInfo().getLocation()));
            }
            menu.addSeparator();
            item(menu, "Design ideas…", "control I", this::designIdeas);
            if (!(s instanceof TextSticker)) {
                item(menu, "Remove background…", null, this::removeBackground);
                if (!ImageLoader.isVector(s.getImagePath())) {
                    item(menu, "Convert to vector (sharp at any size)…", null, this::vectorize);
                }
                if (s.getTintRgb() == null) {
                    item(menu, "Make one ink colour", null, this::makeOneInk);
                }
            }
            menu.addSeparator();
            item(menu, "Rotate 15° right", "control R", () -> rotate(15));
            item(menu, "Rotate 15° left", "control shift R", () -> rotate(-15));
            item(menu, "Mirror", "control M", this::mirror);
            item(menu, "Flip upside down", null, this::flipVertical);
            item(menu, "Centre on the piece", "control E", this::centre);
            item(menu, "Fit to print area", "control shift F", this::fit);
            if (s instanceof TextSticker t) {
                item(menu, t.isArched() ? "Straight text" : "Arched text", null, this::toggleArch);
                item(menu, t.getOutlineRgb() == null ? "Add outline" : "Remove outline", null,
                        () -> setTextOutline(t.getOutlineRgb() == null ? Theme.contrastInk(t.getTintRgb() == null ? 0 : t.getTintRgb()) : null));
            }
            menu.addSeparator();
            item(menu, "Bring forward", null, this::bringForward);
            item(menu, "Send backward", null, this::sendBackward);
            menu.addSeparator();
            item(menu, "Delete", "DELETE", this::delete);
        } else {
            item(menu, "Paste", "control V", this::paste);
            item(menu, "Add text…", null, openText);
            item(menu, "Create with AI…", "control G", openAi);
        }
        return menu;
    }

    private static void item(JPopupMenu menu, String text, String key, Runnable action) {
        JMenuItem item = new JMenuItem(text);
        if (text.startsWith("Design ideas") || text.startsWith("Create with AI")) {
            item.setIcon(Icons.sparkle(14, Theme.ACCENT_TEXT));
        }
        if (key != null) {
            item.setAccelerator(KeyStroke.getKeyStroke(key));
        }
        item.addActionListener(e -> action.run());
        menu.add(item);
    }

    /** Key strokes used by the Edit menu (also shown in the right-click menus). */
    public static KeyStroke key(int code) {
        return KeyStroke.getKeyStroke(code, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
    }

    public static final int COPY = KeyEvent.VK_C, CUT = KeyEvent.VK_X, PASTE = KeyEvent.VK_V, DUPLICATE = KeyEvent.VK_D;

    // ------------------------------------------------------------------ helpers

    private static BufferedImage toBuffered(Image img) {
        if (img instanceof BufferedImage b) {
            return b;
        }
        BufferedImage out = new BufferedImage(Math.max(1, img.getWidth(null)), Math.max(1, img.getHeight(null)), BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.drawImage(img, 0, 0, null);
        g.dispose();
        return out;
    }

    /** A picture on the system clipboard. */
    private record ImageTransfer(Image image) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return image;
        }
    }
}
