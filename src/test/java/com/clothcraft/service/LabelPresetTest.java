package com.clothcraft.service;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.command.EditStickerCommand;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabelPresetTest {

    @Test
    void labelHasBrandSizeAndFabricAndReplacesTheOldOne() throws Exception {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Shirt labelled = LabelPreset.apply(shirt, "Stay Wild", 0xFFFFFF);
        assertEquals(0, shirt.getStickers().size());
        assertEquals(3, labelled.getStickers(PrintArea.LABEL).size());
        assertEquals("Stay Wild", ((TextSticker) labelled.getStickers(PrintArea.LABEL).get(0)).getText());
        assertEquals("SIZE " + shirt.getSize().name(), ((TextSticker) labelled.getStickers(PrintArea.LABEL).get(1)).getText());
        new DesignValidator().validate(labelled);
        Shirt again = LabelPreset.apply(labelled, "", 0);
        assertEquals(3, again.getStickers(PrintArea.LABEL).size());
        assertEquals("CLOTHCRAFT", ((TextSticker) again.getStickers(PrintArea.LABEL).get(0)).getText());
    }

    @Test
    void opacityAndWrapAreKeptAndCanBeUndone() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        Sticker s = new Sticker("a.png", PrintArea.FRONT, 150, 150, 1);
        model.getShirt().addSticker(s);
        CommandHistory history = new CommandHistory();
        history.execute(new EditStickerCommand(model, s, "Opacity", p -> p.setOpacity(40)));
        history.execute(new EditStickerCommand(model, s, "No wrap", p -> p.setWrapAllowed(false)));
        assertEquals(40, s.getOpacity());
        assertFalse(s.isWrapAllowed());
        assertEquals(40, s.copy().getOpacity());
        assertFalse(s.copy().isWrapAllowed());
        s.setPositionWrapping(20, 180);           // wrapping is off: it stays on the front
        assertEquals(PrintArea.FRONT, s.getArea());
        history.undo();
        history.undo();
        assertEquals(100, s.getOpacity());
        assertTrue(s.isWrapAllowed());
    }

    @Test
    void quickPlacementMovesToAnotherPieceInOneStep() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        Sticker s = new Sticker("a.png", PrintArea.FRONT, 150, 150, 1);
        model.getShirt().addSticker(s);
        CommandHistory history = new CommandHistory();
        history.execute(EditStickerCommand.place(model, s, "Label", PrintArea.LABEL, 150, 50, 0.45));
        assertEquals(PrintArea.LABEL, s.getArea());
        assertEquals(0.45, s.getScale(), 1e-9);
        history.undo();
        assertEquals(PrintArea.FRONT, s.getArea());
        assertEquals(1, s.getScale(), 1e-9);
    }
}
