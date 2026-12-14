package com.clothcraft.ui;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.order.Cart;
import com.clothcraft.order.OrderHistory;
import com.clothcraft.persistence.SerializationService;
import com.clothcraft.service.DesignValidator;
import com.clothcraft.service.PriceCalculator;

import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JSplitPane;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.WindowConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Toolkit;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;

/**
 * The main window: menu bar (File, Edit, Order, Help), a top bar, the design editor
 * with the sewing-pattern pieces on the left, the 3D view in the middle and the
 * sidebar (Add, Layers, Shirt, price) on the right.
 */
public class MainFrame extends JFrame {

    private final DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
    private final CommandHistory history = new CommandHistory();
    private final DesignController controller = new DesignController(model, history, this);
    private final SerializationService storage = new SerializationService();
    private final PriceCalculator calculator = new PriceCalculator();
    private final DesignValidator validator = new DesignValidator();
    private final Cart cart = new Cart();
    private final OrderHistory orderHistory;
    private final File historyFile;

    private final JMenuItem undoItem = new JMenuItem("Undo");
    private final JMenuItem redoItem = new JMenuItem("Redo");
    private final SelectionModel selection = new SelectionModel();
    private final TopBar topBar = new TopBar();
    private final com.clothcraft.persistence.AppSettings settings = com.clothcraft.persistence.AppSettings.inUserHome();
    private final ImageUploader uploader;
    private final PrintActions actions;
    private StickerGalleryPanel gallery;
    private PatternPanel editor;
    private ShirtCanvas viewer;
    private JSplitPane split;
    private SidebarPanel sidebar;
    private JPanel content;
    private boolean stacked;
    private boolean fullView;
    private StudioPanel studio;
    private File currentFile;

    public MainFrame(OrderHistory orderHistory, File historyFile) {
        super("ClothCraft");
        this.orderHistory = orderHistory;
        this.historyFile = historyFile;

        uploader = new ImageUploader(controller, selection, this);
        actions = new PrintActions(controller, selection, uploader, this);
        actions.setOpenAi(this::openAi);
        setJMenuBar(createMenuBar());

        // editor (pattern pieces) | 3D view | sidebar
        editor = new PatternPanel(controller, selection);
        viewer = new ShirtCanvas(controller, selection);
        viewer.setOnFullView(this::toggleFullView);
        editor.setOnLiveChange(viewer::refresh);
        viewer.setOnLiveChange(editor::repaint);
        // a dropped .ccd file opens that design; a dropped picture is printed on the piece
        editor.setOnFileDropped((file, area) -> {
            if (file.getName().toLowerCase(java.util.Locale.ROOT).endsWith("." + SerializationService.DESIGN_EXTENSION)) {
                openDesignFile(file);
            } else {
                uploader.upload(file, area);
            }
        });
        editor.setActions(actions);
        viewer.setActions(actions);

        sidebar = new SidebarPanel(
                gallery = new StickerGalleryPanel(controller, selection, uploader, actions),
                new LayersPanel(controller, selection, uploader, actions),
                new CustomizerPanel(controller, this::openSizeRecommender),
                studio = new StudioPanel(viewer, editor::setMarkings),
                new PriceCard(controller, this::addToCart),
                model);
        actions.setOpenText(gallery::addText);
        gallery.setOpenNameNumber(this::openNameNumber);
        gallery.setOpenLabel(this::openLabel);
        viewer.setOnAutoRotateChanged(studio::syncTurntable);

        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, editor, viewer);
        split.setResizeWeight(0.5);
        split.setDividerSize(6);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setBackground(Theme.BG);
        split.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI() {
            @Override
            public javax.swing.plaf.basic.BasicSplitPaneDivider createDefaultDivider() {
                return new javax.swing.plaf.basic.BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(java.awt.Graphics g) {
                        g.setColor(Theme.BG);
                        g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(Theme.BORDER);
                        if (getOrientation() == JSplitPane.VERTICAL_SPLIT) {
                            g.fillRect(0, getHeight() / 2, getWidth(), 1);
                        } else {
                            g.fillRect(getWidth() / 2, 0, 1, getHeight());
                        }
                    }
                };
            }
        });
        split.setContinuousLayout(true);
        split.setOneTouchExpandable(false);

        topBar.undo.addActionListener(e -> controller.undo());
        topBar.redo.addActionListener(e -> controller.redo());
        topBar.open.addActionListener(e -> openDesign());
        topBar.save.addActionListener(e -> saveDesign());
        topBar.cart.addActionListener(e -> openCart());

        content = new JPanel(new BorderLayout());
        content.setBackground(Theme.BG);
        content.add(topBar, BorderLayout.NORTH);
        content.add(split, BorderLayout.CENTER);
        content.add(sidebar, BorderLayout.EAST);
        setContentPane(content);

        // F11 / Esc for the full 3D view, also when the menu does not have the focus
        javax.swing.InputMap keys = getRootPane().getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "fullView");
        keys.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "leaveFullView");
        getRootPane().getActionMap().put("fullView", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                toggleFullView();
            }
        });
        getRootPane().getActionMap().put("leaveFullView", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (fullView) {
                    toggleFullView();
                }
            }
        });

        history.addListener(this::updateEditMenu);
        model.addListener(shirt -> updateStatus());
        updateEditMenu();
        updateStatus();

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                exit();
            }
        });
        setSize(1440, 880);
        setMinimumSize(new java.awt.Dimension(1180, 720));
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ menus

    private JMenuBar createMenuBar() {
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        // a dark menu bar that matches the rest of the window
        JMenuBar bar = new JMenuBar() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(Theme.BG);
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        bar.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JMenu file = new JMenu("File");
        file.add(item("New", KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut), e -> newDesign()));
        file.add(item("Open...", KeyStroke.getKeyStroke(KeyEvent.VK_O, shortcut), e -> openDesign()));
        file.add(item("Save", KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut), e -> saveDesign()));
        file.add(item("Save as\u2026", KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                e -> saveDesignAs()));
        file.add(item("Save as picture (JPEG / PNG)\u2026", KeyStroke.getKeyStroke(KeyEvent.VK_P, shortcut | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                e -> saveAsPicture()));
        file.addSeparator();
        file.add(item("Compare designs...", null, e -> compareDesigns()));
        file.add(item("Export pictures (PNG / JPEG)\u2026", KeyStroke.getKeyStroke(KeyEvent.VK_E, shortcut | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                e -> exportMockups()));
        file.addSeparator();
        file.add(item("Exit", null, e -> exit()));

        JMenu edit = new JMenu("Edit");
        undoItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z, shortcut));
        undoItem.addActionListener(e -> controller.undo());
        redoItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Y, shortcut));
        redoItem.addActionListener(e -> controller.redo());
        edit.add(undoItem);
        edit.add(redoItem);

        edit.addSeparator();
        edit.add(item("Cut", PrintActions.key(KeyEvent.VK_X), e -> actions.cut()));
        edit.add(item("Copy", PrintActions.key(KeyEvent.VK_C), e -> actions.copy()));
        edit.add(item("Paste", PrintActions.key(KeyEvent.VK_V), e -> actions.paste()));
        edit.add(item("Duplicate", PrintActions.key(KeyEvent.VK_D), e -> actions.duplicate()));
        edit.add(item("Delete", KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), e -> actions.delete()));

        JMenu view = new JMenu("View");
        javax.swing.ButtonGroup layoutGroup = new javax.swing.ButtonGroup();
        javax.swing.JRadioButtonMenuItem sideBySide = new javax.swing.JRadioButtonMenuItem("Pattern and 3D side by side", true);
        javax.swing.JRadioButtonMenuItem stackedItem = new javax.swing.JRadioButtonMenuItem("3D on top, pattern below");
        layoutGroup.add(sideBySide);
        layoutGroup.add(stackedItem);
        sideBySide.addActionListener(e -> setStackedLayout(false));
        stackedItem.addActionListener(e -> setStackedLayout(true));
        view.add(sideBySide);
        view.add(stackedItem);
        view.addSeparator();
        view.add(item("Full 3D view (F11)", null, e -> toggleFullView()));
        view.add(item("Look at the inside label", null, e -> viewer.showArea(PrintArea.LABEL)));
        view.add(item("Reset 3D view", null, e -> viewer.resetView()));

        JMenu arrange = new JMenu("Arrange");
        arrange.add(item("Rotate 15\u00b0 right", PrintActions.key(KeyEvent.VK_R), e -> actions.rotate(15)));
        arrange.add(item("Rotate 15\u00b0 left", KeyStroke.getKeyStroke(KeyEvent.VK_R, shortcut | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                e -> actions.rotate(-15)));
        arrange.add(item("Mirror", PrintActions.key(KeyEvent.VK_M), e -> actions.mirror()));
        arrange.add(item("Flip upside down", null, e -> actions.flipVertical()));
        arrange.addSeparator();
        arrange.add(item("Centre on the piece", PrintActions.key(KeyEvent.VK_E), e -> actions.centre()));
        arrange.add(item("Fit to print area", KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcut | java.awt.event.InputEvent.SHIFT_DOWN_MASK),
                e -> actions.fit()));
        arrange.addSeparator();
        arrange.add(item("Bring forward", null, e -> actions.bringForward()));
        arrange.add(item("Send backward", null, e -> actions.sendBackward()));

        JMenu create = new JMenu("Create");
        create.add(item("Create with AI\u2026", PrintActions.key(KeyEvent.VK_G), e -> openAi()));
        create.add(item("Design ideas\u2026", PrintActions.key(KeyEvent.VK_I), e -> actions.designIdeas()));
        create.addSeparator();
        create.add(item("Upload image\u2026", PrintActions.key(KeyEvent.VK_U), e -> gallery.chooseFile()));
        create.add(item("Add text\u2026", PrintActions.key(KeyEvent.VK_T), e -> gallery.addText()));
        create.add(item("Name & number\u2026", PrintActions.key(KeyEvent.VK_J), e -> openNameNumber()));
        create.add(item("Inside neck label\u2026", PrintActions.key(KeyEvent.VK_L), e -> openLabel()));
        create.addSeparator();
        create.add(item("AI settings\u2026", null, e -> new AiSettingsDialog(this, settings).setVisible(true)));

        JMenu order = new JMenu("Order");
        order.add(item("Add to cart...", KeyStroke.getKeyStroke(KeyEvent.VK_K, shortcut), e -> addToCart()));
        order.add(item("Cart...", null, e -> openCart()));
        order.add(item("History...", null, e -> new OrderHistoryDialog(this, orderHistory).setVisible(true)));

        JMenu help = new JMenu("Help");
        help.add(item("Open .ccd files with a double-click + desktop icon", null, e -> setUpFileAssociation()));
        help.add(item("Keyboard shortcuts", null, e -> showShortcuts()));
        help.addSeparator();
        help.add(item("About", null, e -> showAbout()));

        for (JMenu menu : new JMenu[]{file, edit, view, arrange, create, order, help}) {
            menu.setForeground(Theme.MUTED);
            bar.add(menu);
        }
        return bar;
    }

    private static JMenuItem item(String text, KeyStroke key, ActionListener action) {
        JMenuItem item = new JMenuItem(text);
        if (text.startsWith("Design ideas") || text.startsWith("Create with AI")) {
            item.setIcon(Icons.sparkle(14, Theme.ACCENT_TEXT));
        }
        if (key != null) {
            item.setAccelerator(key);
        }
        item.addActionListener(action);
        return item;
    }

    private void updateEditMenu() {
        undoItem.setEnabled(history.canUndo());
        redoItem.setEnabled(history.canRedo());
        topBar.undo.setEnabled(history.canUndo());
        topBar.redo.setEnabled(history.canRedo());
        topBar.undo.setToolTipText(history.canUndo() ? "Undo " + history.peekUndoName().toLowerCase() : "Nothing to undo");
        topBar.redo.setToolTipText(history.canRedo() ? "Redo " + history.peekRedoName().toLowerCase() : "Nothing to redo");
        undoItem.setText(history.canUndo() ? "Undo " + history.peekUndoName().toLowerCase() : "Undo");
        redoItem.setText(history.canRedo() ? "Redo " + history.peekRedoName().toLowerCase() : "Redo");
    }

    private void updateStatus() {
        String name = currentFile == null ? "Untitled" : currentFile.getName();
        setTitle("ClothCraft - " + name);
        topBar.setDesignName(name);
        topBar.setCartCount(cart.getTotalQuantity());
    }

    // ------------------------------------------------------------------ File

    private void newDesign() {
        selection.setSelected(null);
        controller.replaceDesign(ShirtBuilder.defaultShirt());
        currentFile = null;
        updateStatus();
    }

    private JFileChooser designChooser() {
        JFileChooser chooser = new JFileChooser(currentFile);
        chooser.setFileFilter(new FileNameExtensionFilter("ClothCraft designs (*."
                + SerializationService.DESIGN_EXTENSION + ")", SerializationService.DESIGN_EXTENSION));
        return chooser;
    }

    /** Ctrl+S: saves straight into the open file; asks for a name only the first time. */
    private void saveDesign() {
        if (currentFile == null) {
            saveDesignAs();
            return;
        }
        writeDesign(currentFile);
    }

    private void writeDesign(File file) {
        try {
            storage.saveDesign(model.getShirt(), file);
            currentFile = file;
            updateStatus();
            Toast.show(this, "Saved " + file.getName());
        } catch (SaveLoadException e) {
            controller.showError("Save failed", e.getMessage());
        }
    }

    /** Saves what the 3D view shows right now as one JPEG or PNG picture. */
    private void saveAsPicture() {
        JFileChooser chooser = new JFileChooser(currentFile);
        FileNameExtensionFilter jpeg = new FileNameExtensionFilter("JPEG picture (*.jpg)", "jpg", "jpeg");
        FileNameExtensionFilter png = new FileNameExtensionFilter("PNG picture (*.png)", "png");
        chooser.addChoosableFileFilter(jpeg);
        chooser.addChoosableFileFilter(png);
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(jpeg);
        chooser.setDialogTitle("Save as picture \u2013 the shirt as it is turned in the 3D view");
        String base = currentFile == null ? "my-shirt" : currentFile.getName().replaceAll("\\.[^.]+$", "");
        chooser.setSelectedFile(new File(base + ".jpg"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        String lower = file.getName().toLowerCase(java.util.Locale.ROOT);
        if (!lower.endsWith(".jpg") && !lower.endsWith(".jpeg") && !lower.endsWith(".png")) {
            file = new File(file.getParentFile(), file.getName() + (chooser.getFileFilter() == png ? ".png" : ".jpg"));
        }
        if (file.exists() && JOptionPane.showConfirmDialog(this,
                file.getName() + " already exists. Overwrite it?", "Save as picture",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            java.awt.image.BufferedImage picture = MockupExporter.render(model.getShirt(), viewer.getYaw(), 1600, 1600);
            File written = com.clothcraft.persistence.PictureWriter.writeFile(picture, file);
            Toast.show(this, "Saved " + written.getName());
        } catch (java.io.IOException | RuntimeException e) {
            controller.showError("Could not save the picture", e.getMessage());
        }
    }

    private void setUpFileAssociation() {
        com.clothcraft.persistence.FileAssociation association = new com.clothcraft.persistence.FileAssociation();
        if (JOptionPane.showConfirmDialog(this,
                "<html>This makes ClothCraft open with one click:<ul>"
                        + "<li>double-clicking a <b>.ccd</b> design opens it here</li>"
                        + "<li>a <b>ClothCraft</b> icon is put on your desktop</li></ul>"
                        + "Only your own user account is changed (no administrator rights).<br>"
                        + "If you move the program folder later, run this again.</html>",
                "Open .ccd files with a double-click", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            String report = association.install();
            JOptionPane.showMessageDialog(this, report, "Done", JOptionPane.INFORMATION_MESSAGE);
        } catch (java.io.IOException e) {
            controller.showError("Setup failed", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void showShortcuts() {
        JOptionPane.showMessageDialog(this, "<html><table cellpadding=2>"
                + "<tr><td><b>Ctrl+Z / Ctrl+Y</b></td><td>undo / redo (every change)</td></tr>"
                + "<tr><td><b>Ctrl+S</b></td><td>save &nbsp; <b>Ctrl+Shift+S</b> save as</td></tr>"
                + "<tr><td><b>Ctrl+Shift+P</b></td><td>save as picture (JPEG / PNG)</td></tr>"
                + "<tr><td><b>Ctrl+T</b></td><td>add text &nbsp; (double-click a text to edit it)</td></tr>"
                + "<tr><td><b>In the text box</b></td><td>select a word, then A+ / A\u2212 / B / colour</td></tr>"
                + "<tr><td><b>Corner handle</b></td><td>resize &nbsp; <b>side handles</b> stretch</td></tr>"
                + "<tr><td><b>Round handle</b></td><td>rotate (Shift = 15\u00b0 steps)</td></tr>"
                + "<tr><td><b>Ctrl+C / V / D</b></td><td>copy / paste / duplicate</td></tr>"
                + "<tr><td><b>F11</b></td><td>full 3D view</td></tr></table></html>",
                "Keyboard shortcuts", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Save as: always asks for a file name. */
    private void saveDesignAs() {
        JFileChooser chooser = designChooser();
        if (currentFile != null) {
            chooser.setSelectedFile(currentFile);
        }
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().contains(".")) {
            file = new File(file.getParentFile(), file.getName() + "." + SerializationService.DESIGN_EXTENSION);
        }
        if (file.exists() && JOptionPane.showConfirmDialog(this,
                file.getName() + " already exists. Overwrite it?", "Save design",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        writeDesign(file);
    }

    private void openDesign() {
        JFileChooser chooser = designChooser();
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        openDesignFile(chooser.getSelectedFile());
    }

    /** Opens a design file (from the Open dialog, a double-click on a .ccd file or a drop). */
    public void openDesignFile(File file) {
        try {
            Shirt shirt = storage.loadDesign(file);
            selection.setSelected(null);
            controller.replaceDesign(shirt); // also clears the undo history
            currentFile = file;
            updateStatus();
        } catch (SaveLoadException e) {
            controller.showError("Open failed", e.getMessage()); // current design is kept
        }
    }

    private void compareDesigns() {
        JFileChooser chooser = designChooser();
        chooser.setMultiSelectionEnabled(true);
        chooser.setDialogTitle("Select two designs to compare");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File[] files = chooser.getSelectedFiles();
        if (files.length != 2) {
            JOptionPane.showMessageDialog(this, "Please select exactly two design files "
                    + "(hold Ctrl / Cmd to select more than one).", "Compare designs", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            Shirt left = storage.loadDesign(files[0]);
            Shirt right = storage.loadDesign(files[1]);
            new CompareDialog(this, left, files[0].getName(), right, files[1].getName()).setVisible(true);
        } catch (SaveLoadException e) {
            controller.showError("Compare designs", e.getMessage());
        }
    }

    private void exit() {
        if (!cart.isEmpty() && JOptionPane.showConfirmDialog(this,
                "Your cart is not empty. It will be lost when you exit. Exit anyway?", "Exit",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return;
        }
        dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------------ Order

    private void addToCart() {
        Shirt shirt = model.getShirt();
        try {
            validator.validate(shirt);
        } catch (InvalidDesignException e) {
            controller.showError("Cannot add to cart", e.getMessage());
            return;
        }
        AddToCartDialog dialog = new AddToCartDialog(this, shirt, cart); // stores copies of the design
        dialog.setVisible(true);
        if (dialog.getAdded() == 0) {
            return;
        }
        updateStatus();
        String saved = cart.getDiscount() > 0 ? " · you save " + PriceCalculator.format(cart.getDiscount()) : "";
        Toast.show(this, dialog.getAdded() + " shirt(s) added · cart " + PriceCalculator.format(cart.getPrice()) + saved);
    }

    /** Pattern and 3D side by side, or the 3D on top and the pattern below. */
    void setStackedLayout(boolean stackedLayout) {
        if (fullView) {
            toggleFullView();
        }
        stacked = stackedLayout;
        split.setLeftComponent(null);
        split.setRightComponent(null);
        split.setOrientation(stacked ? JSplitPane.VERTICAL_SPLIT : JSplitPane.HORIZONTAL_SPLIT);
        split.setLeftComponent(stacked ? viewer : editor);   // left = top for a vertical split
        split.setRightComponent(stacked ? editor : viewer);
        split.setResizeWeight(0.5);
        split.setDividerLocation(0.5);
        content.revalidate();
        content.repaint();
    }

    /** Showcase: only the 3D shirt fills the window (F11 / Esc to go back). */
    void toggleFullView() {
        fullView = !fullView;
        if (fullView) {
            content.remove(split);
            topBar.setVisible(false);
            sidebar.setVisible(false);
            content.add(viewer, BorderLayout.CENTER);
        } else {
            content.remove(viewer);
            topBar.setVisible(true);
            sidebar.setVisible(true);
            setStackedLayout(stacked);
            content.add(split, BorderLayout.CENTER);
        }
        viewer.setFullViewActive(fullView);
        content.revalidate();
        content.repaint();
        viewer.requestFocusInWindow();
    }

    /** Fills the inside neck label with brand, size and fabric and shows it inside the collar. */
    void openLabel() {
        String brand = JOptionPane.showInputDialog(this,
                "Brand name for the inside neck label (size and fabric are added automatically):", "CLOTHCRAFT");
        if (brand == null) {
            return;
        }
        Shirt shirt = model.getShirt();
        int ink = Theme.contrastInk(shirt.getColorRgb()) == 0xFFFFFF ? 0xFFFFFF : 0x1E1E1E;
        if (controller.execute(new com.clothcraft.command.ApplyDesignCommand(model,
                com.clothcraft.service.LabelPreset.apply(shirt, brand, ink)))) {
            selection.setActiveArea(PrintArea.LABEL);
            if (viewer != null) {
                viewer.showArea(PrintArea.LABEL);
            }
            Toast.show(this, "Inside label added · edit it on the “Back – inside” piece");
        }
    }

    /** Name & number personalisation (team jersey style). */
    void openNameNumber() {
        new NameNumberDialog(this, controller).setVisible(true);
    }

    /**
     * Export: mockup pictures of the 3D shirt and / or the print files (every print at
     * 300 DPI), as PNG, JPEG or both; vector prints can also be saved as SVG.
     */
    private void exportMockups() {
        javax.swing.JCheckBox mockups = new javax.swing.JCheckBox("Mockups of the 3D shirt (front, back, sides, overview)", true);
        javax.swing.JCheckBox prints = new javax.swing.JCheckBox("Print files (every print at 300 DPI, for printing)", true);
        javax.swing.JCheckBox svg = new javax.swing.JCheckBox("Vector prints also as SVG", true);
        javax.swing.JComboBox<com.clothcraft.persistence.PictureWriter.Format> format =
                new javax.swing.JComboBox<>(com.clothcraft.persistence.PictureWriter.Format.values());
        Object[] message = {"What should be exported?", mockups, prints, svg, " ", "File format:", format,
                "<html><small>PNG keeps transparent areas (best for print shops); JPEG is smaller and opens everywhere,"
                        + "<br>transparent parts get a white background.</small></html>"};
        if (JOptionPane.showConfirmDialog(this, message, "Export pictures", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION || !(mockups.isSelected() || prints.isSelected())) {
            return;
        }
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
        chooser.setDialogTitle("Choose a folder for the pictures");
        chooser.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showSaveDialog(this) != javax.swing.JFileChooser.APPROVE_OPTION) {
            return;
        }
        java.io.File folder = chooser.getSelectedFile();
        Shirt design = model.getShirt().copy();
        com.clothcraft.persistence.PictureWriter.Format fmt =
                (com.clothcraft.persistence.PictureWriter.Format) format.getSelectedItem();
        String base = currentFile == null ? "clothcraft" : currentFile.getName().replaceAll("\\.[^.]+$", "");
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        Toast.show(this, "Exporting pictures…");
        new javax.swing.SwingWorker<java.util.List<java.io.File>, Void>() {
            @Override
            protected java.util.List<java.io.File> doInBackground() throws Exception {
                java.util.List<java.io.File> files = new java.util.ArrayList<>();
                if (mockups.isSelected()) {
                    files.addAll(MockupExporter.export(design, folder, base, 900, 1050, fmt));
                }
                if (prints.isSelected()) {
                    files.addAll(PrintFileExporter.export(design, new java.io.File(folder, base + "-print-files"), fmt,
                            svg.isSelected()));
                }
                return files;
            }

            @Override
            protected void done() {
                setCursor(java.awt.Cursor.getDefaultCursor());
                try {
                    java.util.List<java.io.File> files = get();
                    Toast.show(MainFrame.this, files.size() + " files saved in " + folder.getName());
                    if (java.awt.Desktop.isDesktopSupported()) {
                        try {
                            java.awt.Desktop.getDesktop().open(folder);
                        } catch (Exception ignored) {
                            // just do not open the folder
                        }
                    }
                } catch (Exception ex) {
                    controller.showError("Cannot export", String.valueOf(ex.getCause() == null ? ex : ex.getCause()));
                }
            }
        }.execute();
    }

    private void openCart() {
        if (cart.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Your cart is empty. Use Order / Add to cart first.",
                    "Cart", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        new CartDialog(this, cart, orderHistory, () -> storage.saveHistory(orderHistory, historyFile))
                .setVisible(true);
        updateStatus();
    }

    private void openAi() {
        new AiDesignDialog(this, controller, selection, uploader, settings).setVisible(true);
    }

    private void openSizeRecommender() {
        new SizeRecommenderDialog(this, controller).setVisible(true);
    }

    private void showAbout() {
        JOptionPane.showMessageDialog(this,
                "<html><b>ClothCraft</b> 1.0<br>Custom shirt design and order management<br><br>"
                        + "Java homework - Musib Bin Ahmad (FPP9AH)<br>"
                        + "Orders are stored in:<br><small>" + historyFile.getAbsolutePath() + "</small></html>",
                "About ClothCraft", JOptionPane.INFORMATION_MESSAGE);
    }
}
