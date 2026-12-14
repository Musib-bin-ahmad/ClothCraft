package com.clothcraft.ui;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Renders the shirt without a window and checks what can be picked where. */
class ShirtRenderer3DTest {

    private static Set<PrintArea> visibleAreas(ShirtRenderer3D.Frame frame) {
        Set<PrintArea> areas = EnumSet.noneOf(PrintArea.class);
        for (int y = 0; y < frame.image.getHeight(); y += 3) {
            for (int x = 0; x < frame.image.getWidth(); x += 3) {
                ShirtRenderer3D.Pick p = frame.pick(x, y);
                if (p != null) {
                    areas.add(p.area());
                }
            }
        }
        return areas;
    }

    @Test
    void frontViewShowsTheFrontAndTheChestPoint() throws InvalidDesignException {
        ShirtRenderer3D r = new ShirtRenderer3D();
        r.update(new ShirtBuilder().build(), null);
        ShirtRenderer3D.Frame frame = r.render(300, 400, 0, 0, 1);
        ShirtRenderer3D.Pick centre = frame.pick(150, 200);
        assertNotNull(centre);
        assertEquals(PrintArea.FRONT, centre.area());
        assertEquals(150, centre.x(), 8);      // the middle of the front piece
        assertNull(frame.pick(2, 2));           // the corner is background
        assertFalse(visibleAreas(frame).contains(PrintArea.BACK));
    }

    @Test
    void turnedRoundShowsTheBack() {
        ShirtRenderer3D r = new ShirtRenderer3D();
        r.update(ShirtBuilder.defaultShirt(), null);
        ShirtRenderer3D.Frame frame = r.render(300, 400, 180, 0, 1);
        assertEquals(PrintArea.BACK, frame.pick(150, 200).area());
    }

    @Test
    void sleevesAreVisibleOnlyWhenTheShirtHasSleeves() throws InvalidDesignException {
        ShirtRenderer3D r = new ShirtRenderer3D();
        r.update(new ShirtBuilder().sleeves(SleeveType.LONG).build(), null);
        Set<PrintArea> withSleeves = visibleAreas(r.render(300, 400, 0, 0, 1));
        assertTrue(withSleeves.contains(PrintArea.LEFT_SLEEVE));
        assertTrue(withSleeves.contains(PrintArea.RIGHT_SLEEVE));

        Shirt sleeveless = new ShirtBuilder().sleeves(SleeveType.SLEEVELESS).build();
        r.update(sleeveless, null);
        Set<PrintArea> without = visibleAreas(r.render(300, 400, 0, 0, 1));
        assertFalse(without.contains(PrintArea.LEFT_SLEEVE));
        assertFalse(without.contains(PrintArea.RIGHT_SLEEVE));
    }

    @Test
    void theWearersLeftSleeveIsOnTheViewersRight() throws InvalidDesignException {
        ShirtRenderer3D r = new ShirtRenderer3D();
        r.update(new ShirtBuilder().build(), null);
        ShirtRenderer3D.Frame frame = r.render(400, 400, 0, 0, 1);
        double sumLeft = 0, sumRight = 0;
        int nLeft = 0, nRight = 0;
        for (int y = 0; y < 400; y += 2) {
            for (int x = 0; x < 400; x += 2) {
                ShirtRenderer3D.Pick p = frame.pick(x, y);
                if (p != null && p.area() == PrintArea.LEFT_SLEEVE) {
                    sumLeft += x;
                    nLeft++;
                } else if (p != null && p.area() == PrintArea.RIGHT_SLEEVE) {
                    sumRight += x;
                    nRight++;
                }
            }
        }
        assertTrue(nLeft > 0 && nRight > 0);
        assertTrue(sumLeft / nLeft > 200 && sumRight / nRight < 200);
    }
}
