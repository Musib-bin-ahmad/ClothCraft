package com.clothcraft.ui;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads sticker images and keeps them in a cache (HashMap) so each file is only
 * read once. A path that starts with {@value #RESOURCE_PREFIX} refers to an image
 * inside the application (the built-in gallery); any other path is a file on disk.
 */
public final class ImageLoader {

    public static final String RESOURCE_PREFIX = "res:";

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private ImageLoader() {
    }

    /**
     * @throws IOException if the file is missing or is not a readable image
     */
    public static synchronized BufferedImage load(String path) throws IOException {
        BufferedImage cached = CACHE.get(path);
        if (cached != null) {
            return cached;
        }
        BufferedImage image;
        if (isVector(path)) {
            image = vector(path).render(VECTOR_PIXELS, null); // a picture of the vector art
        } else if (path.startsWith(RESOURCE_PREFIX)) {
            String resource = path.substring(RESOURCE_PREFIX.length());
            try (InputStream in = ImageLoader.class.getResourceAsStream(resource)) {
                if (in == null) {
                    throw new IOException("Built-in image not found: " + resource);
                }
                image = ImageIO.read(in);
            }
        } else {
            File file = new File(path);
            if (!file.isFile()) {
                throw new IOException("File not found: " + path);
            }
            image = ImageIO.read(file);
        }
        if (image == null) {
            throw new IOException("Not a readable image: " + path);
        }
        CACHE.put(path, image);
        return image;
    }

    /** Vector art is drawn this wide when a plain picture of it is needed. */
    public static final int VECTOR_PIXELS = 2048;

    private static final Map<String, com.clothcraft.service.VectorArt> VECTORS = new HashMap<>();

    /** True for vector prints (SVG files made by "Convert to vector" or uploaded). */
    public static boolean isVector(String path) {
        return path != null && path.toLowerCase(java.util.Locale.ROOT).endsWith(".svg");
    }

    /** The vector art of an SVG print (cached). */
    public static synchronized com.clothcraft.service.VectorArt vector(String path) throws IOException {
        com.clothcraft.service.VectorArt art = VECTORS.get(path);
        if (art == null) {
            String svg;
            if (path.startsWith(RESOURCE_PREFIX)) {
                try (InputStream in = ImageLoader.class.getResourceAsStream(path.substring(RESOURCE_PREFIX.length()))) {
                    if (in == null) {
                        throw new IOException("Built-in image not found: " + path);
                    }
                    svg = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                }
            } else {
                svg = java.nio.file.Files.readString(new File(path).toPath());
            }
            try {
                art = com.clothcraft.service.VectorArt.fromSvg(svg);
            } catch (RuntimeException e) {
                throw new IOException("This SVG file cannot be read (" + e.getMessage() + ")", e);
            }
            VECTORS.put(path, art);
        }
        return art;
    }

    /** Like {@link #load(String)} but returns null instead of throwing. */
    public static BufferedImage loadOrNull(String path) {
        try {
            return load(path);
        } catch (IOException e) {
            return null;
        }
    }
}
