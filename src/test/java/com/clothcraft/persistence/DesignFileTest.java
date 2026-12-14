package com.clothcraft.persistence;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesignFileTest {

    @TempDir
    Path dir;

    @Test
    void picturesTravelWithTheDesign() throws Exception {
        File picture = dir.resolve("logo.png").toFile();
        byte[] bytes = {1, 2, 3, 4, 5};
        Files.write(picture.toPath(), bytes);
        Shirt shirt = ShirtBuilder.defaultShirt();
        Sticker s = new Sticker(picture.getAbsolutePath(), PrintArea.BACK, 150, 120, 1.2);
        s.setRotation(30);
        shirt.addSticker(s);
        shirt.addSticker(new Sticker("res:/graphics/wave.png"));
        File design = dir.resolve("my.ccd").toFile();
        new SerializationService(dir.resolve("unused").toFile()).saveDesign(shirt, design);

        // "another computer": the original picture is gone
        assertTrue(picture.delete());
        File otherFolder = dir.resolve("other-pc").toFile();
        Shirt loaded = new SerializationService(otherFolder).loadDesign(design);
        Sticker back = loaded.getStickers().get(0);
        assertNotEquals(picture.getAbsolutePath(), back.getImagePath());
        assertTrue(back.getImagePath().startsWith(otherFolder.getAbsolutePath()));
        assertArrayEquals(bytes, Files.readAllBytes(new File(back.getImagePath()).toPath()));
        assertEquals(PrintArea.BACK, back.getArea());
        assertEquals(30, back.getRotation(), 1e-9);
        assertEquals("res:/graphics/wave.png", loaded.getStickers().get(1).getImagePath());
    }

    @Test
    void designsSavedByOlderVersionsStillOpen() throws Exception {
        File old = dir.resolve("old.ccd").toFile();
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(old))) {
            out.writeObject(ShirtBuilder.defaultShirt());
        }
        assertEquals(ShirtBuilder.defaultShirt().getSize(), new SerializationService(dir.toFile()).loadDesign(old).getSize());
    }
}
