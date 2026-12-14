package com.clothcraft.ui;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.command.EditStickerCommand;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextRun;
import com.clothcraft.model.TextSticker;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StyledWordsTest {

    @Test
    void aBiggerRedWordMakesTheTextTallerAndRed() {
        TextSticker plain = new TextSticker("BIG small", PrintArea.FRONT, 0xFFFFFF);
        TextSticker styled = new TextSticker("BIG small", PrintArea.FRONT, 0xFFFFFF);
        styled.setRuns(List.of(new TextRun(0, 3, 2.0, 0xFF0000, false)));
        BufferedImage a = StickerImages.imageFor(plain);
        BufferedImage b = StickerImages.imageFor(styled);
        assertTrue(b.getHeight() > a.getHeight() * 1.5);
        int red = 0;
        for (int y = 0; y < b.getHeight(); y += 3) {
            for (int x = 0; x < b.getWidth(); x += 3) {
                int p = b.getRGB(x, y);
                if ((p >>> 24) > 200 && ((p >> 16) & 0xFF) > 200 && ((p >> 8) & 0xFF) < 60) {
                    red++;
                }
            }
        }
        assertTrue(red > 100, "the big word is red");
    }

    @Test
    void runsAreKeptByCopiesAndUndo() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        TextSticker t = new TextSticker("HELLO WORLD", PrintArea.FRONT, 0xFFFFFF);
        model.getShirt().addSticker(t);
        CommandHistory history = new CommandHistory();
        history.execute(EditStickerCommand.editText(model, t, "HELLO WORLD", null, true, false, true,
                TextSticker.ALIGN_CENTER, 1, List.of(new TextRun(6, 11, 1.5, 0x00FF00, true))));
        assertEquals(1, t.getRuns().size());
        assertEquals(1, ((TextSticker) t.copy()).getRuns().size());
        history.undo();
        assertTrue(t.getRuns().isEmpty());
        // shorter text: the run is cut to fit
        t.setRuns(List.of(new TextRun(3, 50, 2, null, false)));
        t.setText("HEY");
        assertTrue(t.getRuns().isEmpty() || t.getRuns().get(0).end() <= 3);
    }

    @Test
    void stretchMakesThePrintTallerAndCanBeUndone() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        TextSticker t = new TextSticker("TALL", PrintArea.FRONT, 0xFFFFFF);
        model.getShirt().addSticker(t);
        double h = ShirtPainter.stickerBounds(t).getHeight();
        double w = ShirtPainter.stickerBounds(t).getWidth();
        CommandHistory history = new CommandHistory();
        history.execute(EditStickerCommand.stretch(model, t, t.getScale(), 2.0));
        assertEquals(h * 2, ShirtPainter.stickerBounds(t).getHeight(), h * 0.05);
        assertEquals(w, ShirtPainter.stickerBounds(t).getWidth(), w * 0.02);
        assertEquals(2.0, ((Sticker) t.copy()).getStretch(), 1e-9);
        history.undo();
        assertEquals(1.0, t.getStretch(), 1e-9);
    }
}
