package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/** Changes the ink color of a one-color graphic or a text layer. */
public class ChangeStickerInkCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;
    private final int newInk;
    private Integer oldInk;

    public ChangeStickerInkCommand(DesignModel model, Sticker sticker, int newInk) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
        this.newInk = newInk & 0xFFFFFF;
    }

    @Override
    public void execute() {
        oldInk = sticker.getTintRgb();
        sticker.setTintRgb(newInk);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        sticker.setTintRgb(oldInk);
        model.fireDesignChanged();
    }

    @Override
    public String getName() {
        return "Change ink color";
    }
}
