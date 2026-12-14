package com.clothcraft.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptBuilderTest {

    private final PromptBuilder builder = new PromptBuilder();

    @Test
    void containsTheIdeaStyleAndPrintRules() {
        String p = builder.build("a tiger wearing sunglasses", PromptBuilder.Style.STREETWEAR,
                PromptBuilder.Palette.FEW, "", "dark (#1C1C1C)");
        assertTrue(p.contains("a tiger wearing sunglasses"));
        assertTrue(p.contains(PromptBuilder.Style.STREETWEAR.getDescription()));
        assertTrue(p.contains("2 to 3 flat colours"));
        assertTrue(p.contains("plain solid white background"));
        assertTrue(p.contains("No text"));
        assertTrue(p.contains("dark (#1C1C1C) shirt"));
    }

    @Test
    void textIsQuotedExactly() {
        String p = builder.build("koi fish", PromptBuilder.Style.TATTOO, PromptBuilder.Palette.FULL,
                "Stay \"Wild\"", "");
        assertTrue(p.contains("Include the text \"Stay 'Wild'\""));
        assertFalse(p.contains("No text"));
    }

    @Test
    void oneColourDoesNotMentionTheShirtColour() {
        String p = builder.build("rose", PromptBuilder.Style.LINE_ART, PromptBuilder.Palette.ONE, "", "red (#A3262A)");
        assertTrue(p.contains("single solid black colour"));
        assertFalse(p.contains("printed on a"));
    }

    @Test
    void emptyIdeaIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> builder.build("  ", PromptBuilder.Style.VECTOR, PromptBuilder.Palette.FULL, "", ""));
    }
}
