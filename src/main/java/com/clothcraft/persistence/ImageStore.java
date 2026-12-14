package com.clothcraft.persistence;

import com.clothcraft.exception.SaveLoadException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Keeps edited images (for example an upload with its background removed) as PNG files
 * in the application folder, so that a sticker only has to store a file path.
 */
public class ImageStore {

    private final File folder;

    public ImageStore(File folder) {
        this.folder = folder;
    }

    /** The default folder: ~/.clothcraft/images */
    public static ImageStore inUserHome() {
        return new ImageStore(new File(System.getProperty("user.home"), ".clothcraft" + File.separator + "images"));
    }

    /** Saves vector art as a new SVG file and returns its absolute path. */
    public String saveSvg(String svg, String baseName) throws SaveLoadException {
        if (!folder.exists() && !folder.mkdirs()) {
            throw new SaveLoadException("Cannot create the folder " + folder);
        }
        String clean = baseName.replaceAll("\\.[A-Za-z0-9]+$", "").replaceAll("[^A-Za-z0-9_-]", "_");
        File file = new File(folder, (clean.isEmpty() ? "vector" : clean) + "-" + System.currentTimeMillis() + ".svg");
        try {
            java.nio.file.Files.writeString(file.toPath(), svg);
        } catch (IOException e) {
            throw new SaveLoadException("Could not save the vector file: " + e.getMessage(), e);
        }
        return file.getAbsolutePath();
    }

    /**
     * Saves the image as a new PNG file and returns its absolute path.
     *
     * @param baseName a readable name, e.g. the name of the original file
     */
    public String save(BufferedImage image, String baseName) throws SaveLoadException {
        if (!folder.exists() && !folder.mkdirs()) {
            throw new SaveLoadException("Cannot create the folder " + folder);
        }
        String clean = baseName.replaceAll("\\.[A-Za-z0-9]+$", "").replaceAll("[^A-Za-z0-9_-]", "_");
        if (clean.isEmpty()) {
            clean = "image";
        }
        File file = new File(folder, clean + "-" + System.currentTimeMillis() + ".png");
        try {
            if (!ImageIO.write(image, "png", file)) {
                throw new SaveLoadException("No PNG writer is available.");
            }
        } catch (IOException e) {
            throw new SaveLoadException("Could not save the image: " + e.getMessage(), e);
        }
        return file.getAbsolutePath();
    }
}
