package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/** Changes the scale of a sticker (mouse wheel on the canvas). */
public class ResizeStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;
    private final double newScale;
    private double oldScale;

    public ResizeStickerCommand(DesignModel model, Sticker sticker, double newScale) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
        this.newScale = newScale;
    }

    @Override
    public void execute() {
        oldScale = sticker.getScale();
        sticker.setScale(newScale);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        sticker.setScale(oldScale);
        model.fireDesignChanged();
    }

    @Override
    public String getName() {
        return "Resize sticker";
    }
}
