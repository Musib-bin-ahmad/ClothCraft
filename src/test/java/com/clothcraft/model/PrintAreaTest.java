package com.clothcraft.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrintAreaTest {

    @Test
    void sleevesAreRecognised() {
        assertTrue(PrintArea.LEFT_SLEEVE.isSleeve());
        assertTrue(PrintArea.RIGHT_SLEEVE.isSleeve());
        assertFalse(PrintArea.FRONT.isSleeve());
        assertFalse(PrintArea.BACK.isSleeve());
    }

    @Test
    void positionIsLimitedToTheStickersOwnArea() {
        Sticker s = new Sticker("res:/graphics/bolt.png", PrintArea.LEFT_SLEEVE, 500, -50, 1.0);
        assertEquals(PrintArea.LEFT_SLEEVE.getMaxX(), s.getX(), 0.001);
        assertEquals(PrintArea.LEFT_SLEEVE.getMinY(), s.getY(), 0.001);
    }

    @Test
    void newPrintsStartAtTheDefaultPlaceOfTheArea() {
        for (PrintArea area : PrintArea.values()) {
            Sticker s = new Sticker("res:/graphics/bolt.png", area);
            assertEquals(area, s.getArea());
            assertTrue(area.contains(s.getX(), s.getY()));
            assertEquals(area.defaultScale(), s.getScale(), 0.001);
        }
    }

    @Test
    void copyKeepsTheArea() {
        Sticker s = new Sticker("res:/graphics/bolt.png", PrintArea.BACK);
        assertEquals(PrintArea.BACK, s.copy().getArea());
        TextSticker t = new TextSticker("Hi", PrintArea.RIGHT_SLEEVE, 0);
        assertEquals(PrintArea.RIGHT_SLEEVE, t.copy().getArea());
    }

    @Test
    void stickersCanBeListedPerArea() {
        Shirt shirt = com.clothcraft.builder.ShirtBuilder.defaultShirt();
        shirt.addSticker(new Sticker("res:/graphics/bolt.png", PrintArea.FRONT));
        shirt.addSticker(new Sticker("res:/graphics/wave.png", PrintArea.BACK));
        shirt.addSticker(new Sticker("res:/graphics/geo.png", PrintArea.BACK));
        assertEquals(1, shirt.getStickers(PrintArea.FRONT).size());
        assertEquals(2, shirt.getStickers(PrintArea.BACK).size());
        assertEquals(0, shirt.getStickers(PrintArea.LEFT_SLEEVE).size());
    }
}
