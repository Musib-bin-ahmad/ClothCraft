package com.clothcraft.ui;

import com.clothcraft.model.Shirt;
import com.clothcraft.service.PriceCalculator;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Product mockups, like the mockup generator of Printify: the 3D shirt is rendered from
 * the front, back and both sides in high quality and saved as PNG pictures, plus one
 * overview sheet with all views, ready for a shop page or social media.
 */
public final class MockupExporter {

    /** View name -> camera angle (yaw, degrees). */
    static final Map<String, Double> VIEWS = new LinkedHashMap<>();

    static {
        VIEWS.put("front", -18.0);
        VIEWS.put("back", 200.0);
        VIEWS.put("left", -68.0);
        VIEWS.put("right", 68.0);
    }

    private MockupExporter() {
    }

    /** Renders one view, supersampled so the edges are smooth. */
    public static BufferedImage render(Shirt shirt, double yaw, int width, int height) {
        ShirtRenderer3D renderer = new ShirtRenderer3D();
        renderer.update(shirt, null);
        BufferedImage big = renderer.render(width * 2, height * 2, yaw, 6, 1.0).image;
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(big, 0, 0, width, height, null);
        g.dispose();
        return out;
    }

    /**
     * Saves front / back / left / right mockups and an overview sheet into the folder.
     *
     * @param baseName start of the file names, e.g. "my-shirt"
     * @return the files written (the overview sheet last)
     */
    public static List<File> export(Shirt shirt, File folder, String baseName, int width, int height) throws IOException {
        return export(shirt, folder, baseName, width, height, com.clothcraft.persistence.PictureWriter.Format.PNG);
    }

    /** Like {@link #export(Shirt, File, String, int, int)}, as PNG, JPEG or both. */
    public static List<File> export(Shirt shirt, File folder, String baseName, int width, int height,
                                    com.clothcraft.persistence.PictureWriter.Format format) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Cannot create the folder " + folder);
        }
        String base = baseName == null || baseName.isBlank() ? "clothcraft" : baseName.replaceAll("[^A-Za-z0-9_-]+", "-");
        List<File> files = new ArrayList<>();
        List<BufferedImage> views = new ArrayList<>();
        for (Map.Entry<String, Double> v : VIEWS.entrySet()) {
            BufferedImage img = render(shirt, v.getValue(), width, height);
            files.addAll(com.clothcraft.persistence.PictureWriter.write(img, folder, base + "-" + v.getKey(), format));
            views.add(img);
        }
        files.addAll(com.clothcraft.persistence.PictureWriter.write(sheet(shirt, views), folder, base + "-overview", format));
        return files;
    }

    /** All views side by side with a caption. */
    static BufferedImage sheet(Shirt shirt, List<BufferedImage> views) {
        int w = views.get(0).getWidth() / 2, h = views.get(0).getHeight() / 2;
        int gap = 12, top = 64;
        BufferedImage out = new BufferedImage(views.size() * w + (views.size() + 1) * gap, h + top + gap,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x0F1116));
        g.fillRect(0, 0, out.getWidth(), out.getHeight());
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString("ClothCraft", gap + 4, 38);
        g.setColor(new Color(0x9CA3AF));
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        String info = shirt.getShortDescription() + "  ·  " + PriceCalculator.format(new PriceCalculator().calculate(shirt));
        g.drawString(info, gap + 140, 37);
        for (int i = 0; i < views.size(); i++) {
            g.drawImage(views.get(i), gap + i * (w + gap), top, w, h, null);
        }
        g.dispose();
        return out;
    }
}
