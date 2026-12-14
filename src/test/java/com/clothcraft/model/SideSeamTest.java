package com.clothcraft.model;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.command.MoveStickerCommand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SideSeamTest {

    @Test
    void seamFollowsThePatternEdge() {
        assertEquals(72, SideSeam.halfWidth(118), 1e-9);  // armpit (222, 118)
        assertEquals(80, SideSeam.halfWidth(262), 1e-9);  // hem (230, 262)
        assertTrue(SideSeam.isBeyondSeam(60, 200));
        assertFalse(SideSeam.isBeyondSeam(150, 200));
    }

    @Test
    void thePointPastOneSeamIsInsideTheOtherPiece() {
        double y = 200;
        double hw = SideSeam.halfWidth(y);
        // 5 units past the front's left edge = 5 units inside the back's right edge
        assertEquals(150 + hw - 5, SideSeam.toOtherPiece(150 - hw - 5, y), 1e-9);
        // and back again
        assertEquals(150 - hw - 5, SideSeam.toOtherPiece(150 + hw - 5, y), 1e-9);
    }

    @Test
    void shearCoefficientsMatchHalfWidth() {
        double[] c = SideSeam.shiftCoefficients();
        for (double y = 118; y <= 262; y += 12) {
            assertEquals(2 * SideSeam.halfWidth(y), c[0] * y + c[1], 1e-9);
        }
    }

    @Test
    void draggingPastTheSeamMovesThePrintToTheBackAndUndoBringsItBack() throws Exception {
        DesignModel model = new DesignModel(ShirtBuilder.defaultShirt());
        Sticker s = new Sticker("a.png", PrintArea.FRONT, 100, 180, 1);
        model.getShirt().addSticker(s);
        s.setPositionWrapping(60, 180);          // centre past the left side seam
        assertEquals(PrintArea.BACK, s.getArea());
        assertEquals(SideSeam.toOtherPiece(60, 180), s.getX(), 1e-9);
        s.setPositionWrapping(200, 180);         // a normal move on the back (no seam crossed)
        assertEquals(PrintArea.BACK, s.getArea());

        CommandHistory history = new CommandHistory();
        Sticker t = new Sticker("b.png", PrintArea.FRONT, 100, 180, 1);
        model.getShirt().addSticker(t);
        history.execute(new MoveStickerCommand(model, t, PrintArea.FRONT, 100, 180, PrintArea.BACK, 220, 180));
        assertEquals(PrintArea.BACK, t.getArea());
        history.undo();
        assertEquals(PrintArea.FRONT, t.getArea());
        assertEquals(100, t.getX(), 1e-9);
    }

    @Test
    void sleevePrintsDoNotWrap() {
        Sticker s = new Sticker("a.png", PrintArea.LEFT_SLEEVE, 50, 30, 0.6);
        s.setPositionWrapping(-40, 30);
        assertEquals(PrintArea.LEFT_SLEEVE, s.getArea());
        assertEquals(PrintArea.LEFT_SLEEVE.getMinX(), s.getX(), 1e-9);
    }
}
