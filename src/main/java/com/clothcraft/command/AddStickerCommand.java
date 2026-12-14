package com.clothcraft.command;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignValidator;

import java.util.Objects;

/** Puts a new sticker on the shirt. */
public class AddStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;

    public AddStickerCommand(DesignModel model, Sticker sticker) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
    }

    @Override
    public void execute() throws InvalidDesignException {
        if (model.getShirt().getStickers().size() >= DesignValidator.MAX_STICKERS) {
            throw new InvalidDesignException("A shirt can have at most "
                    + DesignValidator.MAX_STICKERS + " stickers.");
        }
        model.getShirt().addSticker(sticker);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        model.getShirt().removeSticker(sticker);
        model.fireDesignChanged();
    }

    public Sticker getSticker() {
        return sticker;
    }

    @Override
    public String getName() {
        return "Add sticker";
    }
}
