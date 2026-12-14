package com.clothcraft.service;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.fabric.Denim;
import com.clothcraft.fabric.Silk;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator();

    @Test
    void defaultShirt() {
        // (12 base + 1 round collar + 2 short sleeves + 0 pocket) * 1.0 cotton * 1.0 size M
        assertEquals(15.00, calculator.calculate(ShirtBuilder.defaultShirt()), 0.001);
    }

    @Test
    void allOptionsFabricAndSize() throws InvalidDesignException {
        Shirt shirt = new ShirtBuilder()
                .collar(CollarType.POLO)          // +3
                .sleeves(SleeveType.LONG)         // +4
                .pocket(PocketOption.BOTH)        // +3
                .fabric(new Denim())              // x1.4
                .size(Size.XXL)                   // x1.2
                .build();
        // (12 + 3 + 4 + 3) * 1.4 * 1.2 = 36.96
        assertEquals(36.96, calculator.calculate(shirt), 0.001);
    }

    @Test
    void stickersAreAddedAfterTheMultipliers() throws InvalidDesignException {
        Shirt shirt = new ShirtBuilder()
                .fabric(new Silk())
                .addSticker(new Sticker("res:/graphics/sparkle.png"))
                .addSticker(new Sticker("res:/graphics/wave.png"))
                .build();
        // 15 * 2.0 + 2 * 2.5 = 35
        assertEquals(35.00, calculator.calculate(shirt), 0.001);
    }

    @Test
    void sizeFactors() {
        assertEquals(1.0, calculator.getSizeFactor(Size.S), 1e-9);
        assertEquals(1.1, calculator.getSizeFactor(Size.XL), 1e-9);
        assertEquals(1.2, calculator.getSizeFactor(Size.XXL), 1e-9);
    }

    @Test
    void roundingAndFormatting() {
        assertEquals(10.13, PriceCalculator.round(10.125000001), 1e-9);
        assertEquals("€7.50", PriceCalculator.format(7.5));
    }

    @Test
    void nullShirtIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(null));
    }
}
