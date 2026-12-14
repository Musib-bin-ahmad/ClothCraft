package com.clothcraft.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PrintQualityTest {

    @Test
    void dpiFromPixelsAndCentimetres() {
        assertEquals(300, PrintQuality.dpi(3000, 25.4), 0.001);
        assertEquals(0, PrintQuality.dpi(100, 0), 0.001);
    }

    @Test
    void grades() {
        assertEquals(PrintQuality.Grade.GREAT, PrintQuality.grade(300));
        assertEquals(PrintQuality.Grade.GOOD, PrintQuality.grade(160));
        assertEquals(PrintQuality.Grade.OK, PrintQuality.grade(120));
        assertEquals(PrintQuality.Grade.LOW, PrintQuality.grade(60));
        assertEquals(25.4, PrintQuality.maxGoodWidthCm(1500), 0.001);
    }
}
