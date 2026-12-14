package com.clothcraft.fabric;

import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FabricTest {

    @Test
    void multipliers() {
        assertEquals(1.0, new Cotton().getPriceMultiplier(), 1e-9);
        assertEquals(1.4, new Denim().getPriceMultiplier(), 1e-9);
        assertEquals(1.3, new Linen().getPriceMultiplier(), 1e-9);
        assertEquals(2.0, new Silk().getPriceMultiplier(), 1e-9);
    }

    @Test
    void fabricsOfTheSameClassAreEqual() {
        assertEquals(new Cotton(), new Cotton());
        assertEquals(new Cotton().hashCode(), new Cotton().hashCode());
        assertNotEquals(new Cotton(), new Silk());
    }

    @Test
    void registryFindsFabricsByName() {
        assertEquals(new Denim(), FabricRegistry.get("denim"));
        assertEquals(new Denim(), FabricRegistry.get("DENIM"));
        assertNull(FabricRegistry.get("wool"));
        assertEquals(new Cotton(), FabricRegistry.getDefault());
    }

    @Test
    void registryListsAllFabricsInOrder() {
        List<Fabric> all = FabricRegistry.getAll();
        assertEquals(4, all.size());
        assertEquals("Cotton", all.get(0).getName());
        assertSame(all.get(1), FabricRegistry.get("denim"));
    }

    @Test
    void everyTextureChangesTheImage() {
        for (Fabric fabric : FabricRegistry.getAll()) {
            BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setColor(java.awt.Color.GRAY);
            g.fillRect(0, 0, 40, 40);
            fabric.paintTexture(g, new Rectangle2D.Double(0, 0, 40, 40));
            g.dispose();
            boolean changed = false;
            for (int x = 0; x < 40 && !changed; x++) {
                for (int y = 0; y < 40 && !changed; y++) {
                    changed = image.getRGB(x, y) != java.awt.Color.GRAY.getRGB();
                }
            }
            assertTrue(changed, fabric.getName() + " texture should draw something");
        }
    }
}
