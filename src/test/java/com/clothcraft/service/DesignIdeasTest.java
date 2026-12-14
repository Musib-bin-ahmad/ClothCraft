package com.clothcraft.service;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesignIdeasTest {

    private final DesignIdeas ideas = new DesignIdeas();
    private final DesignValidator validator = new DesignValidator();

    private static Sticker graphic() {
        Sticker s = new Sticker("res:/graphics/sunset.png");
        s.setTintRgb(0xFFFFFF);
        return s;
    }

    @Test
    void everyIdeaIsValidAndHasAUniqueName() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Sticker g = graphic();
        shirt.addSticker(g);
        List<DesignIdeas.Idea> list = ideas.generate(shirt, g);
        assertTrue(list.size() >= 8);
        Set<String> names = new HashSet<>();
        for (DesignIdeas.Idea idea : list) {
            assertTrue(validator.isValid(idea.design()), idea.name());
            assertTrue(names.add(idea.name()));
            assertFalse(idea.design().getStickers().isEmpty());
        }
    }

    @Test
    void theCurrentDesignIsNotChanged() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Sticker g = graphic();
        shirt.addSticker(g);
        ideas.generate(shirt, g);
        assertEquals(1, shirt.getStickers().size());
        assertEquals(150, g.getX(), 0.001);
        assertEquals(0xFFFFFF, shirt.getColorRgb());
    }

    @Test
    void noSleeveIdeaForSleevelessShirts() throws InvalidDesignException {
        Shirt shirt = new ShirtBuilder().sleeves(SleeveType.SLEEVELESS).build();
        Sticker g = graphic();
        shirt.addSticker(g);
        for (DesignIdeas.Idea idea : ideas.generate(shirt, g)) {
            assertTrue(idea.design().getStickers(PrintArea.LEFT_SLEEVE).isEmpty());
        }
    }

    @Test
    void backIdeasReallyUseTheBack() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Sticker g = graphic();
        shirt.addSticker(g);
        DesignIdeas.Idea back = ideas.generate(shirt, g).stream().filter(i -> i.name().equals("Back only")).findFirst().orElseThrow();
        assertEquals(1, back.design().getStickers(PrintArea.BACK).size());
        assertTrue(back.design().getStickers(PrintArea.FRONT).isEmpty());
    }

    @Test
    void colourIdeasOnlyForRecolourablePrints() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Sticker photo = new Sticker("/tmp/photo.png"); // no ink colour
        shirt.addSticker(photo);
        for (DesignIdeas.Idea idea : ideas.generate(shirt, photo)) {
            assertNotEquals("Inverted", idea.name());
            assertNotEquals("Tonal", idea.name());
        }
    }

    @Test
    void invertedChangesShirtAndInk() {
        Shirt shirt = ShirtBuilder.defaultShirt(); // white shirt
        Sticker g = graphic();
        g.setTintRgb(0x1E1E1E);
        shirt.addSticker(g);
        DesignIdeas.Idea inv = ideas.generate(shirt, g).stream().filter(i -> i.name().equals("Inverted")).findFirst().orElseThrow();
        assertEquals(0x1C1C1C, inv.design().getColorRgb());
        assertEquals(Integer.valueOf(0xF4F1EA), inv.design().getStickers().get(0).getTintRgb());
    }

    @Test
    void printMustBeOnTheShirt() {
        assertThrows(IllegalArgumentException.class, () -> ideas.generate(ShirtBuilder.defaultShirt(), graphic()));
    }
}
