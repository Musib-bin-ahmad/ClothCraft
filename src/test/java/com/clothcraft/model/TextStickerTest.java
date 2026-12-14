package com.clothcraft.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextStickerTest {

    @Test
    void storesTrimmedTextAndInk() {
        TextSticker t = new TextSticker("  Golden Hour ", 0xFFFFFF);
        assertEquals("Golden Hour", t.getText());
        assertEquals(Integer.valueOf(0xFFFFFF), t.getTintRgb());
        assertTrue(t.getImagePath().startsWith(TextSticker.PATH_PREFIX));
    }

    @Test
    void emptyOrTooLongTextIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new TextSticker("   ", 0));
        assertThrows(IllegalArgumentException.class, () -> new TextSticker("x".repeat(TextSticker.MAX_LENGTH + 1), 0));
    }

    @Test
    void copyKeepsTheTypeAndValues() {
        TextSticker t = new TextSticker("Hi", 120, 200, 2.0, 0x123456);
        Sticker copy = t.copy();
        assertNotSame(t, copy);
        assertTrue(copy instanceof TextSticker);
        assertEquals("Hi", ((TextSticker) copy).getText());
        assertEquals(120, copy.getX(), 0.001);
        assertEquals(2.0, copy.getScale(), 0.001);
        assertEquals(Integer.valueOf(0x123456), copy.getTintRgb());
    }

    @Test
    void shirtCopyKeepsTextLayers() {
        Shirt shirt = com.clothcraft.builder.ShirtBuilder.defaultShirt();
        shirt.addSticker(new TextSticker("Hi", 0));
        assertTrue(shirt.copy().getStickers().get(0) instanceof TextSticker);
    }

    @Test
    void displayNames() {
        assertEquals("sunset", new Sticker("res:/graphics/sunset.png").getDisplayName());
        assertEquals("“Hi”", new TextSticker("Hi", 0).getDisplayName());
    }

    @Test
    void imageStickerInkIsOptional() {
        Sticker s = new Sticker("res:/graphics/sunset.png");
        assertEquals(null, s.getTintRgb());
        s.setTintRgb(0xFF000000 | 0xABCDEF);
        assertEquals(Integer.valueOf(0xABCDEF), s.getTintRgb());
        assertEquals(Integer.valueOf(0xABCDEF), s.copy().getTintRgb());
    }
}
