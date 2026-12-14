package com.clothcraft.ui;

import com.clothcraft.command.AddStickerCommand;
import com.clothcraft.command.ReplaceStickerCommand;
import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.persistence.ImageStore;

import javax.imageio.ImageIO;
import java.awt.Component;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * The upload flow, shared by the Upload button, drag & drop and the layer list:
 * read the image, offer the background remover, store the edited copy and add
 * (or replace) the print with an undoable command.
 */
public class ImageUploader {

    private final DesignController controller;
    private final SelectionModel selection;
    private final Component parent;
    private final ImageStore store = ImageStore.inUserHome();

    public ImageUploader(DesignController controller, SelectionModel selection, Component parent) {
        this.controller = controller;
        this.selection = selection;
        this.parent = parent;
    }

    /** Uploads an image file onto the given print area. */
    public void upload(File file, PrintArea area) {
        if (ImageLoader.isVector(file.getName())) {
            // an SVG file is already vector art: it is used as it is (sharp at any size)
            try {
                ImageLoader.vector(file.getAbsolutePath());
            } catch (IOException e) {
                controller.showError("Cannot use this file", e.getMessage());
                return;
            }
            Sticker sticker = new Sticker(file.getAbsolutePath(), area);
            if (controller.execute(new AddStickerCommand(controller.getModel(), sticker))) {
                selection.setSelected(sticker);
                Toast.show(parent, "Vector file added – sharp at any size");
            }
            return;
        }
        BufferedImage image;
        try {
            image = ImageIO.read(file);
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            controller.showError("Cannot use this file", file.getName() + " is not a readable PNG or JPG image.");
            return; // nothing is added
        }
        addPicture(image, file.getName(), file.getAbsolutePath(), area, false, false);
    }

    /** Adds a picture that is only in memory (pasted from the clipboard). */
    public void uploadImage(BufferedImage image, String name, PrintArea area) {
        addPicture(image, name, null, area, false, false);
    }

    /** Adds a picture made by the AI: its white background is removed right away. */
    public void addGenerated(BufferedImage image, String name, PrintArea area, boolean oneInk) {
        addPicture(image, name, null, area, true, oneInk);
    }

    private void addPicture(BufferedImage image, String name, String originalPath, PrintArea area,
                            boolean autoRemove, boolean oneInk) {
        Result r = edit(image, name, originalPath, autoRemove, oneInk);
        if (r == null) {
            return;
        }
        Sticker sticker = new Sticker(r.path(), area);
        if (r.oneInk()) {
            sticker.setTintRgb(Theme.contrastInk(controller.getModel().getShirt().getColorRgb()));
        }
        if (controller.execute(new AddStickerCommand(controller.getModel(), sticker))) {
            selection.setSelected(sticker);
            Toast.show(parent, "Added to the " + area.getDisplayName().toLowerCase() + "  ·  Ctrl+I for design ideas");
        }
    }

    /** Opens the background remover for an image print that is already on the shirt. */
    public void editExisting(Sticker sticker) {
        BufferedImage image = ImageLoader.loadOrNull(sticker.getImagePath());
        if (image == null) {
            controller.showError("Cannot edit", "The image file of this layer cannot be read any more.");
            return;
        }
        Result r = edit(image, sticker.getDisplayName(), null, false, false);
        if (r == null || r.path().equals(sticker.getImagePath())) {
            return;
        }
        Sticker replacement = new Sticker(r.path(), sticker.getArea(), sticker.getX(), sticker.getY(), sticker.getScale());
        sticker.copyLookTo(replacement); // rotation, flips, opacity, stretch, wrap
        replacement.setTintRgb(r.oneInk() ? Theme.contrastInk(controller.getModel().getShirt().getColorRgb()) : null);
        controller.execute(new ReplaceStickerCommand(controller.getModel(), sticker, replacement));
        selection.setSelected(replacement);
        Toast.show(parent, "Image updated");
    }

    /** Turns an image print into a one-colour print whose ink can be changed. */
    public void makeOneInk(Sticker sticker) {
        BufferedImage image = ImageLoader.loadOrNull(sticker.getImagePath());
        if (image == null) {
            controller.showError("Cannot edit", "The image file of this layer cannot be read any more.");
            return;
        }
        try {
            String path = store.save(new com.clothcraft.service.BackgroundRemover().toInkMask(image),
                    sticker.getDisplayName() + "-ink");
            Sticker replacement = new Sticker(path, sticker.getArea(), sticker.getX(), sticker.getY(), sticker.getScale());
            sticker.copyLookTo(replacement); // rotation, flips, opacity, stretch, wrap
            replacement.setTintRgb(Theme.contrastInk(controller.getModel().getShirt().getColorRgb()));
            controller.execute(new ReplaceStickerCommand(controller.getModel(), sticker, replacement));
            selection.setSelected(replacement);
            Toast.show(parent, "Now one colour – change it with Ink colour");
        } catch (SaveLoadException e) {
            controller.showError("Cannot save the image", e.getMessage());
        }
    }

    private record Result(String path, boolean oneInk) {
    }

    /** Shows the background remover. Returns the path to use and the ink mode, or null if cancelled. */
    private Result edit(BufferedImage image, String name, String originalPath, boolean autoRemove, boolean oneInk) {
        Window owner = javax.swing.SwingUtilities.getWindowAncestor(parent);
        BackgroundRemovalDialog dialog = new BackgroundRemovalDialog(owner, image, name, autoRemove, oneInk);
        BackgroundRemovalDialog.Choice choice = dialog.showDialog();
        try {
            return switch (choice) {
                case CANCEL -> null;
                case ORIGINAL -> new Result(originalPath != null ? originalPath : store.save(image, name), false);
                case EDITED -> new Result(store.save(dialog.getResult(), name + "-cutout"), dialog.isOneInk());
            };
        } catch (SaveLoadException e) {
            controller.showError("Cannot save the image", e.getMessage());
            return null;
        }
    }
}
