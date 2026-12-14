package com.clothcraft.persistence;

import com.clothcraft.exception.SaveLoadException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void savesAReadablePngInTheFolder() throws SaveLoadException, IOException {
        ImageStore store = new ImageStore(tempDir.resolve("images").toFile());
        BufferedImage img = new BufferedImage(8, 6, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(1, 1, 0x80FF0000);

        String path = store.save(img, "my photo.jpg");

        File file = new File(path);
        assertTrue(file.isFile());
        assertTrue(file.getName().startsWith("my_photo-"));
        assertTrue(file.getName().endsWith(".png"));
        BufferedImage back = ImageIO.read(file);
        assertEquals(8, back.getWidth());
        assertEquals(0x80, back.getRGB(1, 1) >>> 24); // transparency is kept
    }
}
