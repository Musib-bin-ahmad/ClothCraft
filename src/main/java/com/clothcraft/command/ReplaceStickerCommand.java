package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/**
 * Replaces one layer with another at the same place in the layer list, e.g. an
 * uploaded image with the same image after its background was removed.
 */
public class ReplaceStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker oldSticker;
    private final Sticker newSticker;
    private int index = -1;

    public ReplaceStickerCommand(DesignModel model, Sticker oldSticker, Sticker newSticker) {
        this.model = Objects.requireNonNull(model, "model");
        this.oldSticker = Objects.requireNonNull(oldSticker, "oldSticker");
        this.newSticker = Objects.requireNonNull(newSticker, "newSticker");
    }

    @Override
    public void execute() {
        index = model.getShirt().removeSticker(oldSticker);
        if (index >= 0) {
            model.getShirt().addSticker(index, newSticker);
            model.fireDesignChanged();
        }
    }

    @Override
    public void undo() {
        if (index >= 0) {
            model.getShirt().removeSticker(newSticker);
            model.getShirt().addSticker(index, oldSticker);
            model.fireDesignChanged();
        }
    }

    @Override
    public String getName() {
        return "Edit image";
    }
}
