package com.clothcraft.model;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.command.EditStickerCommand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiLineTextTest {

    @Test
    void linesAlignmentAndSpacingAreKeptByCopies() {
        TextSticker t = new TextSticker("  NO PAIN\r\nNO GAIN  ", PrintArea.FRONT, 0xFFFFFF);
        assertEquals("NO PAIN\nNO GAIN", t.getText());
        assertEquals(2, t.getLines().length);
        t.setAlign(TextSticker.ALIGN_RIGHT);
        t.setLineSpacing(1.4);
        TextSticker c = (TextSticker) t.copy();
        assertEquals(TextSticker.ALIGN_RIGHT, c.getAlign());
        assertEquals(1.4, c.getLineSpacing(), 1e-9);
        assertEquals(2, ((TextSticker) t.placedAt(PrintArea.BACK, 150, 120, 1)).getLines().length);
        assertTrue(t.getDisplayName().contains("…"));
    }

    @Test
    void urduTextWithSpacesIsKept() {
        TextSticker t = new TextSticker("زندگی  خوبصورت ہے", PrintArea.FRONT, 0);
        assertEquals("زندگی  خوبصورت ہے", t.getText());
    }

    @Test
    void tooManyLinesOrCharactersAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TextSticker("a\nb\nc\nd\ne\nf\ng", 0));
        TextSticker t = new TextSticker("ok", 0);
        assertThrows(IllegalArgumentException.class, () -> t.setText(" "));
        assertEquals("ok", t.getText());
    }

    @Test
    void editingTextIsOneUndoStep() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        TextSticker t = new TextSticker("HELLO", PrintArea.FRONT, 0xFFFFFF);
        model.getShirt().addSticker(t);
        CommandHistory history = new CommandHistory();
        history.execute(EditStickerCommand.editText(model, t, "محبت\nاور امید", "Noto Nastaliq Urdu", false, false, false,
                TextSticker.ALIGN_RIGHT, 1.2));
        assertEquals("محبت\nاور امید", t.getText());
        assertEquals("Noto Nastaliq Urdu", t.getFontName());
        assertEquals(TextSticker.ALIGN_RIGHT, t.getAlign());
        history.undo();
        assertEquals("HELLO", t.getText());
        assertNull(t.getFontName());
        assertEquals(TextSticker.ALIGN_CENTER, t.getAlign());
        history.redo();
        assertEquals(2, t.getLines().length);
    }
}
