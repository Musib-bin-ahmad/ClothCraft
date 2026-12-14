package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;

import java.util.Objects;

/**
 * Moves a sticker from one position to another. The canvas moves the sticker
 * live while the mouse is dragged and creates one command when the button is
 * released, so a whole drag is a single undo step.
 */
public class MoveStickerCommand implements Command {

    private final DesignModel model;
    private final Sticker sticker;
    private final double fromX, fromY, toX, toY;
    private final PrintArea fromArea, toArea;

    public MoveStickerCommand(DesignModel model, Sticker sticker,
                              double fromX, double fromY, double toX, double toY) {
        this(model, sticker, sticker.getArea(), fromX, fromY, sticker.getArea(), toX, toY);
    }

    /** A move that may also take the print round a side seam onto the other piece. */
    public MoveStickerCommand(DesignModel model, Sticker sticker, PrintArea fromArea, double fromX, double fromY,
                              PrintArea toArea, double toX, double toY) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
        this.fromArea = Objects.requireNonNull(fromArea, "fromArea");
        this.toArea = Objects.requireNonNull(toArea, "toArea");
        this.fromX = fromX;
        this.fromY = fromY;
        this.toX = toX;
        this.toY = toY;
    }

    @Override
    public void execute() {
        sticker.moveTo(toArea, toX, toY);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        sticker.moveTo(fromArea, fromX, fromY);
        model.fireDesignChanged();
    }

    @Override
    public String getName() {
        return "Move sticker";
    }
}
