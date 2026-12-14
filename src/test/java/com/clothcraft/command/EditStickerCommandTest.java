package com.clothcraft.command;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.ColorZone;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import com.clothcraft.service.PriceCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EditStickerCommandTest {

    private DesignModel model;
    private CommandHistory history;
    private Sticker sticker;

    @BeforeEach
    void setUp() throws Exception {
        model = new DesignModel(ShirtBuilder.defaultShirt());
        history = new CommandHistory();
        sticker = new Sticker("a.png", PrintArea.FRONT, 120, 200, 1);
        history.execute(new AddStickerCommand(model, sticker));
    }

    @Test
    void rotateUndoRedo() throws Exception {
        history.execute(EditStickerCommand.rotate(model, sticker, 15));
        history.execute(EditStickerCommand.rotate(model, sticker, 15));
        assertEquals(30, sticker.getRotation(), 1e-9);
        history.undo();
        assertEquals(15, sticker.getRotation(), 1e-9);
        history.redo();
        assertEquals(30, sticker.getRotation(), 1e-9);
    }

    @Test
    void mirrorTogglesAndUndoes() throws Exception {
        history.execute(EditStickerCommand.flipHorizontal(model, sticker));
        assertTrue(sticker.isFlippedH());
        history.undo();
        assertFalse(sticker.isFlippedH());
    }

    @Test
    void centreAndFit() throws Exception {
        history.execute(EditStickerCommand.centreHorizontally(model, sticker));
        assertEquals(PrintArea.FRONT.defaultX(), sticker.getX(), 1e-9);
        assertEquals(200, sticker.getY(), 1e-9);
        history.execute(EditStickerCommand.fit(model, sticker, 60, 60));
        assertTrue(sticker.getScale() > 1.5, "a square print fills the chest");
        history.undo();
        assertEquals(1, sticker.getScale(), 1e-9);
    }

    @Test
    void textOutlineCanBeUndone() throws Exception {
        TextSticker t = new TextSticker("HI", PrintArea.BACK, 0xFFFFFF);
        history.execute(new AddStickerCommand(model, t));
        history.execute(new EditStickerCommand(model, t, "Outline", p -> ((TextSticker) p).setOutlineRgb(0)));
        assertEquals(Integer.valueOf(0), t.getOutlineRgb());
        history.undo();
        assertNull(t.getOutlineRgb());
    }

    @Test
    void colourBlockingCostsExtraAndUndoes() throws Exception {
        PriceCalculator calc = new PriceCalculator();
        double before = calc.calculate(model.getShirt());
        history.execute(new ChangeBlockColorCommand(model, ColorZone.SLEEVES, 0x1C1C1C));
        assertEquals(0x1C1C1C, model.getShirt().getSleeveColorRgb());
        assertEquals(before + PriceCalculator.COLOR_BLOCK_PRICE, calc.calculate(model.getShirt()), 0.001);
        history.execute(new ChangeBlockColorCommand(model, ColorZone.HEM, 0xA3262A));
        history.execute(new ChangeBlockColorCommand(model, ColorZone.CUFFS, 0xFFFFFF));
        // colour blocking costs the same for one or more zones
        assertEquals(before + PriceCalculator.COLOR_BLOCK_PRICE, calc.calculate(model.getShirt()), 0.001);
        history.undo();
        history.undo();
        assertNull(model.getShirt().getZoneColorOverride(ColorZone.HEM));
        history.undo();
        assertNull(model.getShirt().getZoneColorOverride(ColorZone.SLEEVES));
        assertEquals(before, calc.calculate(model.getShirt()), 0.001);
    }
}
