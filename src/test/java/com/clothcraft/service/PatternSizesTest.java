package com.clothcraft.service;

import com.clothcraft.model.Size;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternSizesTest {

    private final PatternSizes sizes = new PatternSizes();

    @Test
    void piecesGrowWithTheSize() {
        Size[] all = Size.values();
        for (int i = 1; i < all.length; i++) {
            assertTrue(sizes.frontWidth(all[i]) > sizes.frontWidth(all[i - 1]));
            assertTrue(sizes.bodyLength(all[i]) > sizes.bodyLength(all[i - 1]));
            assertTrue(sizes.longSleeveLength(all[i]) > sizes.shortSleeveLength(all[i]));
        }
    }

    @Test
    void convertsShirtUnitsToCentimetres() {
        // size M: the front (160 units) is 51 cm wide
        assertEquals(51, sizes.toCm(PatternSizes.FRONT_WIDTH_UNITS, Size.M));
        assertEquals(26, sizes.toCm(80, Size.M));
        assertEquals(30, sizes.toCm(80, Size.XXL));
    }
}
