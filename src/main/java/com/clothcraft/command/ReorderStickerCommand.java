package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/** Moves a sticker up or down in the layer list (changes what is drawn on top). */
public class ReorderStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;
    private final int newIndex;
    private int oldIndex = -1;

    public ReorderStickerCommand(DesignModel model, Sticker sticker, int newIndex) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
        this.newIndex = newIndex;
    }

    @Override
    public void execute() {
        oldIndex = model.getShirt().getStickers().indexOf(sticker);
        model.getShirt().moveSticker(sticker, newIndex);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        if (oldIndex >= 0) {
            model.getShirt().moveSticker(sticker, oldIndex);
            model.fireDesignChanged();
        }
    }

    @Override
    public String getName() {
        return "Reorder layer";
    }
}
