package com.clothcraft.persistence;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.fabric.Denim;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.order.Cart;
import com.clothcraft.order.OrderHistory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SerializationServiceTest {

    @TempDir
    Path tempDir;

    private final SerializationService service = new SerializationService();

    @Test
    void designRoundTrip() throws InvalidDesignException, SaveLoadException {
        Shirt original = new ShirtBuilder()
                .collar(CollarType.V_NECK).sleeves(SleeveType.LONG).fabric(new Denim())
                .color(0x336699).pocket(PocketOption.BOTH).size(Size.XL)
                .addSticker(new Sticker("res:/graphics/sparkle.png", 120, 200, 1.5))
                .build();
        File file = tempDir.resolve("design.ccd").toFile();

        service.saveDesign(original, file);
        Shirt loaded = service.loadDesign(file);

        assertEquals(CollarType.V_NECK, loaded.getCollar());
        assertEquals(SleeveType.LONG, loaded.getSleeves());
        assertEquals(new Denim(), loaded.getFabric());
        assertEquals(0x336699, loaded.getColorRgb());
        assertEquals(PocketOption.BOTH, loaded.getPocket());
        assertEquals(Size.XL, loaded.getSize());
        assertEquals(1, loaded.getStickers().size());
        Sticker s = loaded.getStickers().get(0);
        assertEquals("res:/graphics/sparkle.png", s.getImagePath());
        assertEquals(120, s.getX(), 0.001);
        assertEquals(200, s.getY(), 0.001);
        assertEquals(1.5, s.getScale(), 0.001);
    }

    @Test
    void textLayerAndInkSurviveSaving() throws SaveLoadException {
        Shirt shirt = ShirtBuilder.defaultShirt();
        shirt.addSticker(new com.clothcraft.model.TextSticker("Golden Hour", 150, 220, 1.7, 0xF4F1EA));
        Sticker graphic = new Sticker("res:/graphics/sunset.png");
        graphic.setTintRgb(0x1E1E1E);
        shirt.addSticker(graphic);
        File file = tempDir.resolve("text.ccd").toFile();

        service.saveDesign(shirt, file);
        Shirt loaded = service.loadDesign(file);

        com.clothcraft.model.TextSticker text = (com.clothcraft.model.TextSticker) loaded.getStickers().get(0);
        assertEquals("Golden Hour", text.getText());
        assertEquals(Integer.valueOf(0xF4F1EA), text.getTintRgb());
        assertEquals(Integer.valueOf(0x1E1E1E), loaded.getStickers().get(1).getTintRgb());
    }

    @Test
    void printAreasSurviveSaving() throws SaveLoadException {
        Shirt shirt = ShirtBuilder.defaultShirt();
        shirt.addSticker(new Sticker("res:/graphics/wave.png", com.clothcraft.model.PrintArea.BACK));
        shirt.addSticker(new Sticker("res:/graphics/bolt.png", com.clothcraft.model.PrintArea.LEFT_SLEEVE));
        File file = tempDir.resolve("areas.ccd").toFile();
        service.saveDesign(shirt, file);
        Shirt loaded = service.loadDesign(file);
        assertEquals(1, loaded.getStickers(com.clothcraft.model.PrintArea.BACK).size());
        assertEquals(1, loaded.getStickers(com.clothcraft.model.PrintArea.LEFT_SLEEVE).size());
    }

    @Test
    void historyRoundTrip() throws InvalidDesignException, SaveLoadException {
        OrderHistory history = new OrderHistory();
        Cart cart = new Cart();
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 3);
        history.placeOrder(cart);
        File file = tempDir.resolve("sub/folder/history.ser").toFile(); // folders are created

        service.saveHistory(history, file);
        OrderHistory loaded = service.loadHistory(file);

        assertEquals(1, loaded.size());
        assertEquals(45.0, loaded.getOrders().get(0).getPrice(), 0.001);
        // the next id continues after loading
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 1);
        assertEquals(2, loaded.placeOrder(cart).getId());
    }

    @Test
    void missingHistoryFileGivesEmptyHistory() throws SaveLoadException {
        assertTrue(service.loadHistory(tempDir.resolve("none.ser").toFile()).isEmpty());
    }

    @Test
    void damagedFileIsReported() throws IOException {
        File file = tempDir.resolve("broken.ccd").toFile();
        Files.writeString(file.toPath(), "this is not a serialized design");
        assertThrows(SaveLoadException.class, () -> service.loadDesign(file));
    }

    @Test
    void wrongKindOfFileIsReported() throws SaveLoadException {
        File file = tempDir.resolve("history-not-design.ccd").toFile();
        service.saveHistory(new OrderHistory(), file);
        assertThrows(SaveLoadException.class, () -> service.loadDesign(file));
    }

    @Test
    void missingDesignFileIsReported() {
        assertThrows(SaveLoadException.class, () -> service.loadDesign(tempDir.resolve("nope.ccd").toFile()));
    }

    @Test
    void writeErrorIsReported() {
        File folder = tempDir.toFile(); // a folder cannot be written as a file
        assertThrows(SaveLoadException.class, () -> service.saveDesign(ShirtBuilder.defaultShirt(), folder));
    }
}
