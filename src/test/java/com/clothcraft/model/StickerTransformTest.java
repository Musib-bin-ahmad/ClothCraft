package com.clothcraft.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StickerTransformTest {

    @Test
    void rotationIsKeptBetweenMinus180And180() {
        Sticker s = new Sticker("a.png");
        s.setRotation(200);
        assertEquals(-160, s.getRotation(), 1e-9);
        s.setRotation(-190);
        assertEquals(170, s.getRotation(), 1e-9);
        s.setRotation(360);
        assertEquals(0, s.getRotation(), 1e-9);
        assertFalse(s.isTransformed());
    }

    @Test
    void copyAndPlacedAtKeepRotationAndMirroring() {
        Sticker s = new Sticker("a.png", PrintArea.FRONT, 150, 150, 1.2);
        s.setRotation(30);
        s.setFlippedH(true);
        s.setTintRgb(0xFF0000);
        Sticker c = s.copy();
        assertEquals(30, c.getRotation(), 1e-9);
        assertTrue(c.isFlippedH());
        assertFalse(c.isFlippedV());
        Sticker moved = s.placedAt(PrintArea.BACK, 140, 120, 0.8);
        assertEquals(PrintArea.BACK, moved.getArea());
        assertEquals(0.8, moved.getScale(), 1e-9);
        assertEquals(30, moved.getRotation(), 1e-9);
        assertEquals(Integer.valueOf(0xFF0000), moved.getTintRgb());
    }

    @Test
    void textKeepsOutlineAndArch() {
        TextSticker t = new TextSticker("TEAM", PrintArea.BACK, 0xFFFFFF);
        t.setOutlineRgb(0x000000);
        t.setArched(true);
        t.setRotation(-10);
        TextSticker c = (TextSticker) t.placedAt(PrintArea.FRONT, 150, 150, 1);
        assertEquals(Integer.valueOf(0), c.getOutlineRgb());
        assertTrue(c.isArched());
        assertEquals(-10, c.getRotation(), 1e-9);
        assertTrue(((TextSticker) t.copy()).isArched());
    }

    @Test
    void colourBlockingIsCopiedAndDefaultsToTheBody() {
        Shirt shirt = com.clothcraft.builder.ShirtBuilder.defaultShirt();
        assertEquals(shirt.getColorRgb(), shirt.getSleeveColorRgb());
        assertFalse(shirt.isColorBlocked());
        shirt.setZoneColor(ColorZone.SLEEVES, 0x123456);
        shirt.setZoneColor(ColorZone.COLLAR, 0xABCDEF);
        shirt.setZoneColor(ColorZone.HEM, 0x111111);
        assertEquals(0x123456, shirt.getZoneColorRgb(ColorZone.CUFFS)); // cuffs follow the sleeves
        shirt.setZoneColor(ColorZone.CUFFS, 0x222222);
        Shirt copy = shirt.copy();
        assertEquals(0x123456, copy.getSleeveColorRgb());
        assertEquals(0xABCDEF, copy.getZoneColorRgb(ColorZone.COLLAR));
        assertEquals(0x222222, copy.getZoneColorRgb(ColorZone.CUFFS));
        assertEquals(0x111111, copy.getZoneColorRgb(ColorZone.HEM));
        assertTrue(copy.isColorBlocked());
        copy.setZoneColor(ColorZone.HEM, null);
        assertEquals(copy.getColorRgb(), copy.getZoneColorRgb(ColorZone.HEM));
    }
}
