package com.clothcraft.ui;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;
import com.clothcraft.persistence.PictureWriter;
import com.clothcraft.service.Vectorizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportTest {

    @TempDir
    Path dir;

    @Test
    void bothFormatsAreWrittenAndJpegHasAWhiteBackground() throws Exception {
        BufferedImage img = new BufferedImage(40, 20, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, 20, 20); // the right half stays transparent
        g.dispose();
        List<File> files = PictureWriter.write(img, dir.toFile(), "logo", PictureWriter.Format.BOTH);
        assertEquals(2, files.size());
        BufferedImage jpg = ImageIO.read(dir.resolve("logo.jpg").toFile());
        assertTrue((jpg.getRGB(30, 10) & 0xFFFFFF) > 0xF0F0F0, "transparent part is white in the JPEG");
        BufferedImage png = ImageIO.read(dir.resolve("logo.png").toFile());
        assertEquals(0, png.getRGB(30, 10) >>> 24); // the PNG keeps the transparency
    }

    @Test
    void printFilesAre300DpiAndVectorsAlsoSvg() throws Exception {
        BufferedImage logo = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = logo.createGraphics();
        g.setColor(Color.BLACK);
        g.fillOval(10, 10, 80, 80);
        g.dispose();
        File svg = dir.resolve("logo.svg").toFile();
        Files.writeString(svg.toPath(), Vectorizer.trace(logo, 1, 1).toSvg());
        Shirt shirt = ShirtBuilder.defaultShirt();
        shirt.addSticker(new Sticker(svg.getAbsolutePath(), PrintArea.FRONT, 150, 150, 1.0));
        shirt.addSticker(new TextSticker("HELLO", PrintArea.BACK, 0x000000));
        File out = dir.resolve("prints").toFile();
        List<File> files = PrintFileExporter.export(shirt, out, PictureWriter.Format.PNG, true);
        assertEquals(3, files.size()); // vector png + svg, text png
        assertTrue(files.stream().anyMatch(f -> f.getName().endsWith(".svg")));
        BufferedImage vec = ImageIO.read(files.get(0));
        // 1.0 × 60 units ≈ 19 cm on size M → about 2250 px at 300 DPI
        assertTrue(vec.getWidth() > 2000 && vec.getWidth() < 2500, "width " + vec.getWidth());
    }
}
