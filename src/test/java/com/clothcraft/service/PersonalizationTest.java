package com.clothcraft.service;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.TextSticker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersonalizationTest {

    private final Personalization.Style style = new Personalization.Style(0xFFFFFF, 0x000000, null, false);

    @Test
    void nameAndNumberOnTheBackAndASmallNumberOnTheChest() throws Exception {
        Shirt original = ShirtBuilder.defaultShirt();
        Shirt s = Personalization.apply(original, "Smith", "10", style, true, t -> 0.5);
        assertEquals(0, original.getStickers().size());
        assertEquals(2, s.getStickers(PrintArea.BACK).size());
        assertEquals(1, s.getStickers(PrintArea.FRONT).size());
        TextSticker name = (TextSticker) s.getStickers(PrintArea.BACK).get(0);
        TextSticker number = (TextSticker) s.getStickers(PrintArea.BACK).get(1);
        assertEquals("Smith", name.getText());
        assertEquals(Integer.valueOf(0), name.getOutlineRgb());
        assertTrue(number.getY() > name.getY(), "number below the name");
        assertTrue(number.getScale() > name.getScale(), "number is bigger");
        new DesignValidator().validate(s);
    }

    @Test
    void onlyANumber() {
        Shirt s = Personalization.apply(ShirtBuilder.defaultShirt(), " ", "7", style, false, t -> 1.4);
        assertEquals(1, s.getStickers().size());
    }

    @Test
    void invalidInput() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        assertThrows(IllegalArgumentException.class, () -> Personalization.apply(shirt, "", "", style, false, t -> 1));
        assertThrows(IllegalArgumentException.class, () -> Personalization.apply(shirt, "A", "12a", style, false, t -> 1));
        assertThrows(IllegalArgumentException.class, () -> Personalization.apply(shirt, "A", "1000", style, false, t -> 1));
    }
}
