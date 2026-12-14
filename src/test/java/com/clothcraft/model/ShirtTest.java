package com.clothcraft.model;

import com.clothcraft.fabric.Cotton;
import com.clothcraft.fabric.Silk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShirtTest {

    private Shirt shirt;

    @BeforeEach
    void setUp() {
        shirt = new Shirt(CollarType.ROUND, SleeveType.SHORT, new Cotton(), 0xFF0000, PocketOption.NONE, Size.M);
    }

    @Test
    void copyIsDeep() {
        Sticker sticker = new Sticker("res:/graphics/sparkle.png");
        shirt.addSticker(sticker);

        Shirt copy = shirt.copy();
        copy.setFabric(new Silk());
        copy.getStickers().get(0).setPosition(120, 120);

        assertEquals(new Cotton(), shirt.getFabric());
        assertNotSame(sticker, copy.getStickers().get(0));
        assertEquals(150, sticker.getX(), 0.001);
    }

    @Test
    void stickerListIsReadOnly() {
        assertThrows(UnsupportedOperationException.class,
                () -> shirt.getStickers().add(new Sticker("res:/graphics/sparkle.png")));
    }

    @Test
    void removeStickerReturnsIndex() {
        Sticker a = new Sticker("res:/graphics/sparkle.png");
        Sticker b = new Sticker("res:/graphics/wave.png");
        shirt.addSticker(a);
        shirt.addSticker(b);
        assertEquals(1, shirt.removeSticker(b));
        assertEquals(-1, shirt.removeSticker(b));
        assertEquals(1, shirt.getStickers().size());
    }

    @Test
    void stickerPositionIsLimitedToTheBody() {
        Sticker s = new Sticker("res:/graphics/sparkle.png", -500, 9999, 1.0);
        assertEquals(Shirt.BODY_LEFT, s.getX(), 0.001);
        assertEquals(Shirt.BODY_BOTTOM, s.getY(), 0.001);
    }

    @Test
    void stickerScaleIsLimited() {
        Sticker s = new Sticker("res:/graphics/sparkle.png");
        s.setScale(100);
        assertEquals(Sticker.MAX_SCALE, s.getScale(), 0.001);
        s.setScale(0);
        assertEquals(Sticker.MIN_SCALE, s.getScale(), 0.001);
    }

    @Test
    void colorIsStoredAsRgbAndShownAsHex() {
        shirt.setColorRgb(0xFF1E90FF); // alpha bits are dropped
        assertEquals(0x1E90FF, shirt.getColorRgb());
        assertEquals("#1E90FF", shirt.getColorHex());
        assertTrue(shirt.getDescription().contains("#1E90FF"));
    }
}
