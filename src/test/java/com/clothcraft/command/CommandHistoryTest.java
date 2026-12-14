package com.clothcraft.command;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.fabric.Silk;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandHistoryTest {

    private DesignModel model;
    private CommandHistory history;
    private int notifications;

    @BeforeEach
    void setUp() {
        model = new DesignModel(ShirtBuilder.defaultShirt());
        model.addListener(shirt -> notifications++);
        history = new CommandHistory();
        notifications = 0;
    }

    @Test
    void nothingToUndoOrRedoAtStart() {
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        assertNull(history.peekUndoName());
    }

    @Test
    void undoAndRedoAChange() throws InvalidDesignException {
        history.execute(new ChangeCollarCommand(model, CollarType.POLO));
        assertEquals(CollarType.POLO, model.getShirt().getCollar());
        assertEquals("Change collar", history.peekUndoName());

        history.undo();
        assertEquals(CollarType.ROUND, model.getShirt().getCollar());
        assertTrue(history.canRedo());

        history.redo();
        assertEquals(CollarType.POLO, model.getShirt().getCollar());
        assertFalse(history.canRedo());
    }

    @Test
    void undoesInReverseOrder() throws InvalidDesignException {
        history.execute(new ChangeSizeCommand(model, Size.L));
        history.execute(new ChangeColorCommand(model, 0x00FF00));
        history.execute(new ChangeFabricCommand(model, new Silk()));

        history.undo();
        assertEquals(0x00FF00, model.getShirt().getColorRgb());
        history.undo();
        assertEquals(0xFFFFFF, model.getShirt().getColorRgb());
        assertEquals(Size.L, model.getShirt().getSize());
        history.undo();
        assertEquals(Size.M, model.getShirt().getSize());
        assertFalse(history.canUndo());
    }

    @Test
    void newChangeClearsRedo() throws InvalidDesignException {
        history.execute(new ChangeSleevesCommand(model, SleeveType.LONG));
        history.undo();
        assertTrue(history.canRedo());
        history.execute(new ChangePocketCommand(model, PocketOption.LEFT_CHEST));
        assertFalse(history.canRedo());
    }

    @Test
    void invalidChangeIsRejectedAndDesignKept() throws InvalidDesignException {
        history.execute(new ChangeCollarCommand(model, CollarType.POLO));
        int before = notifications;

        assertThrows(InvalidDesignException.class,
                () -> history.execute(new ChangeSleevesCommand(model, SleeveType.SLEEVELESS)));

        assertEquals(SleeveType.SHORT, model.getShirt().getSleeves());
        assertEquals("Change collar", history.peekUndoName()); // not recorded
        assertEquals(before, notifications);                    // views not disturbed
    }

    @Test
    void listenersAreNotified() throws InvalidDesignException {
        history.execute(new ChangeCollarCommand(model, CollarType.V_NECK));
        history.undo();
        assertEquals(2, notifications);
    }

    @Test
    void addAndRemoveSticker() throws InvalidDesignException {
        Sticker a = new Sticker("res:/graphics/sparkle.png");
        Sticker b = new Sticker("res:/graphics/wave.png");
        history.execute(new AddStickerCommand(model, a));
        history.execute(new AddStickerCommand(model, b));
        history.execute(new RemoveStickerCommand(model, a));
        assertEquals(1, model.getShirt().getStickers().size());

        history.undo(); // a comes back at its old position in the list
        assertEquals(a, model.getShirt().getStickers().get(0));
        history.undo();
        history.undo();
        assertEquals(0, model.getShirt().getStickers().size());
    }

    @Test
    void stickerLimitIsEnforced() throws InvalidDesignException {
        for (int i = 0; i < DesignValidator.MAX_STICKERS; i++) {
            history.execute(new AddStickerCommand(model, new Sticker("res:/graphics/sparkle.png")));
        }
        assertThrows(InvalidDesignException.class,
                () -> history.execute(new AddStickerCommand(model, new Sticker("res:/graphics/sparkle.png"))));
    }

    @Test
    void moveAndResizeSticker() throws InvalidDesignException {
        Sticker s = new Sticker("res:/graphics/sparkle.png", 150, 150, 1.0);
        history.execute(new AddStickerCommand(model, s));
        history.execute(new MoveStickerCommand(model, s, 150, 150, 120, 200));
        history.execute(new ResizeStickerCommand(model, s, 2.0));
        assertEquals(120, s.getX(), 0.001);
        assertEquals(2.0, s.getScale(), 0.001);

        history.undo();
        assertEquals(1.0, s.getScale(), 0.001);
        history.undo();
        assertEquals(150, s.getX(), 0.001);
        assertEquals(150, s.getY(), 0.001);
    }

    @Test
    void reorderLayers() throws InvalidDesignException {
        Sticker a = new Sticker("res:/graphics/sunset.png");
        Sticker b = new Sticker("res:/graphics/wave.png");
        Sticker c = new Sticker("res:/graphics/palm.png");
        history.execute(new AddStickerCommand(model, a));
        history.execute(new AddStickerCommand(model, b));
        history.execute(new AddStickerCommand(model, c));

        history.execute(new ReorderStickerCommand(model, a, 2)); // bring a to the top
        assertEquals(a, model.getShirt().getStickers().get(2));
        assertEquals(b, model.getShirt().getStickers().get(0));

        history.undo();
        assertEquals(a, model.getShirt().getStickers().get(0));
    }

    @Test
    void changeInkColor() throws InvalidDesignException {
        Sticker s = new Sticker("res:/graphics/sunset.png");
        s.setTintRgb(0xFFFFFF);
        history.execute(new AddStickerCommand(model, s));
        history.execute(new ChangeStickerInkCommand(model, s, 0x1E1E1E));
        assertEquals(Integer.valueOf(0x1E1E1E), s.getTintRgb());
        history.undo();
        assertEquals(Integer.valueOf(0xFFFFFF), s.getTintRgb());
    }

    @Test
    void sleeveCannotBeRemovedWhileItHasPrints() throws InvalidDesignException {
        history.execute(new AddStickerCommand(model, new Sticker("res:/graphics/bolt.png",
                com.clothcraft.model.PrintArea.LEFT_SLEEVE)));
        assertThrows(InvalidDesignException.class,
                () -> history.execute(new ChangeSleevesCommand(model, SleeveType.SLEEVELESS)));
        assertEquals(SleeveType.SHORT, model.getShirt().getSleeves());
        history.execute(new ChangeSleevesCommand(model, SleeveType.LONG)); // other sleeves are fine
    }

    @Test
    void replaceLayerKeepsItsPlace() throws InvalidDesignException {
        Sticker a = new Sticker("res:/graphics/sunset.png");
        Sticker b = new Sticker("res:/graphics/wave.png");
        history.execute(new AddStickerCommand(model, a));
        history.execute(new AddStickerCommand(model, b));
        Sticker cut = new Sticker("/tmp/cutout.png", a.getArea(), a.getX(), a.getY(), a.getScale());
        history.execute(new ReplaceStickerCommand(model, a, cut));
        assertEquals(cut, model.getShirt().getStickers().get(0));
        history.undo();
        assertEquals(a, model.getShirt().getStickers().get(0));
        assertEquals(2, model.getShirt().getStickers().size());
    }

    @Test
    void applyDesignIsOneUndoStep() throws InvalidDesignException {
        com.clothcraft.model.Shirt before = model.getShirt();
        com.clothcraft.model.Shirt other = ShirtBuilder.defaultShirt();
        other.setColorRgb(0x123456);
        history.execute(new ApplyDesignCommand(model, other));
        assertEquals(0x123456, model.getShirt().getColorRgb());
        history.undo();
        assertEquals(before, model.getShirt());
    }

    @Test
    void clearForgetsEverything() throws InvalidDesignException {
        history.execute(new ChangeCollarCommand(model, CollarType.NONE));
        history.undo();
        history.clear();
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
    }

    @Test
    void historyListenerIsCalled() throws InvalidDesignException {
        int[] calls = {0};
        history.addListener(() -> calls[0]++);
        history.execute(new ChangeCollarCommand(model, CollarType.NONE));
        history.undo();
        history.redo();
        assertEquals(3, calls[0]);
    }
}
