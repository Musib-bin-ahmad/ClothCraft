package com.clothcraft.builder;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.fabric.Cotton;
import com.clothcraft.fabric.Linen;
import com.clothcraft.fabric.Silk;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShirtBuilderTest {

    @Test
    void defaults() throws InvalidDesignException {
        Shirt shirt = new ShirtBuilder().build();
        assertEquals(CollarType.ROUND, shirt.getCollar());
        assertEquals(SleeveType.SHORT, shirt.getSleeves());
        assertEquals(new Cotton(), shirt.getFabric());
        assertEquals(0xFFFFFF, shirt.getColorRgb());
        assertEquals(PocketOption.NONE, shirt.getPocket());
        assertEquals(Size.M, shirt.getSize());
        assertEquals(0, shirt.getStickers().size());
    }

    @Test
    void allOptionsAreApplied() throws InvalidDesignException {
        Shirt shirt = new ShirtBuilder()
                .collar(CollarType.V_NECK).sleeves(SleeveType.LONG).fabric(new Linen())
                .color(0x123456).pocket(PocketOption.LEFT_CHEST).size(Size.XL)
                .addSticker(new Sticker("res:/graphics/sunset.png"))
                .build();
        assertEquals(CollarType.V_NECK, shirt.getCollar());
        assertEquals(SleeveType.LONG, shirt.getSleeves());
        assertEquals(new Linen(), shirt.getFabric());
        assertEquals(0x123456, shirt.getColorRgb());
        assertEquals(PocketOption.LEFT_CHEST, shirt.getPocket());
        assertEquals(Size.XL, shirt.getSize());
        assertEquals(1, shirt.getStickers().size());
    }

    @Test
    void stickersAreCopied() throws InvalidDesignException {
        Sticker sticker = new Sticker("res:/graphics/sunset.png");
        Shirt shirt = new ShirtBuilder().addSticker(sticker).build();
        assertNotSame(sticker, shirt.getStickers().get(0));
    }

    @Test
    void sleevelessPoloIsRejected() {
        ShirtBuilder builder = new ShirtBuilder().collar(CollarType.POLO).sleeves(SleeveType.SLEEVELESS);
        assertThrows(InvalidDesignException.class, builder::build);
    }

    @Test
    void silkWithTwoPocketsIsRejected() {
        ShirtBuilder builder = new ShirtBuilder().fabric(new Silk()).pocket(PocketOption.BOTH);
        assertThrows(InvalidDesignException.class, builder::build);
    }

    @Test
    void missingOptionIsRejected() {
        assertThrows(InvalidDesignException.class, () -> new ShirtBuilder().fabric(null).build());
        assertThrows(InvalidDesignException.class, () -> new ShirtBuilder().collar(null).build());
    }

    @Test
    void sleevePrintsNeedSleeves() {
        ShirtBuilder builder = new ShirtBuilder().sleeves(SleeveType.SLEEVELESS)
                .addSticker(new Sticker("res:/graphics/bolt.png", com.clothcraft.model.PrintArea.RIGHT_SLEEVE));
        assertThrows(InvalidDesignException.class, builder::build);
    }

    @Test
    void tooManyStickersAreRejected() {
        ShirtBuilder builder = new ShirtBuilder();
        for (int i = 0; i <= DesignValidator.MAX_STICKERS; i++) {
            builder.addSticker(new Sticker("res:/graphics/sparkle.png"));
        }
        assertThrows(InvalidDesignException.class, builder::build);
    }
}
