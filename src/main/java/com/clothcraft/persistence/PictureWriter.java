package com.clothcraft.persistence;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Writes pictures as PNG, JPEG or both. PNG keeps transparency (best for printing);
 * JPEG is smaller and opens everywhere, but has no transparency, so transparent parts
 * get a white background.
 */
public final class PictureWriter {

    /** The file formats the user can choose. */
    public enum Format {
        PNG("PNG (keeps transparency)"), JPEG("JPEG (smaller, white background)"), BOTH("Both PNG and JPEG");

        private final String label;

        Format(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** JPEG quality, 0 … 1. */
    public static final float JPEG_QUALITY = 0.92f;

    private PictureWriter() {
    }

    /**
     * Writes the picture as {@code baseName.png} and / or {@code baseName.jpg} in the folder.
     *
     * @return the files written
     */
    public static List<File> write(BufferedImage image, File folder, String baseName, Format format) throws IOException {
        List<File> files = new ArrayList<>();
        if (format != Format.JPEG) {
            File png = new File(folder, baseName + ".png");
            if (!ImageIO.write(image, "png", png)) {
                throw new IOException("No PNG writer available");
            }
            files.add(png);
        }
        if (format != Format.PNG) {
            File jpg = new File(folder, baseName + ".jpg");
            writeJpeg(onWhite(image), jpg);
            files.add(jpg);
        }
        return files;
    }

    /**
     * Writes the picture to exactly this file; the extension decides the format
     * ({@code .jpg}/{@code .jpeg} = JPEG on white, anything else = PNG). A file without an
     * extension gets {@code .jpg}.
     *
     * @return the file written (may have a new extension)
     */
    public static File writeFile(BufferedImage image, File file) throws IOException {
        String name = file.getName().toLowerCase(java.util.Locale.ROOT);
        if (!name.contains(".")) {
            file = new File(file.getParentFile(), file.getName() + ".jpg");
            name = name + ".jpg";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            writeJpeg(onWhite(image), file);
        } else {
            if (!ImageIO.write(image, "png", file)) {
                throw new IOException("No PNG writer available");
            }
        }
        return file;
    }

    /** The picture on a white background, without an alpha channel (JPEG cannot store one). */
    public static BufferedImage onWhite(BufferedImage image) {
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(image, 0, 0, null);
        g.dispose();
        return rgb;
    }

    private static void writeJpeg(BufferedImage rgb, File file) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("No JPEG writer available");
        }
        ImageWriter writer = writers.next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(JPEG_QUALITY);
        if (file.exists() && !file.delete()) {
            throw new IOException("Cannot replace " + file.getName());
        }
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(rgb, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
