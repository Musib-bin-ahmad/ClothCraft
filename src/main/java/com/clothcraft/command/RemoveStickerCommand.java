package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/** Removes a sticker; undo puts it back at the same position in the drawing order. */
public class RemoveStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;
    private int index = -1;

    public RemoveStickerCommand(DesignModel model, Sticker sticker) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
    }

    @Override
    public void execute() {
        index = model.getShirt().removeSticker(sticker);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        if (index >= 0) {
            model.getShirt().addSticker(index, sticker);
            model.fireDesignChanged();
        }
    }

    @Override
    public String getName() {
        return "Remove sticker";
    }
}
