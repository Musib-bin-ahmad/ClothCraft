package com.clothcraft.ui;

import com.clothcraft.model.Shirt;
import com.clothcraft.model.Sticker;
import com.clothcraft.persistence.PictureWriter;
import com.clothcraft.service.PatternSizes;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Print files for production: every print of the design as its own picture at 300 DPI
 * of its real printed size (or the image's own resolution if that is smaller – enlarging
 * would not add detail), as PNG / JPEG, and vector prints also as SVG.
 */
public final class PrintFileExporter {

    public static final int PRINT_DPI = 300;

    private PrintFileExporter() {
    }

    /** @return the files written */
    public static List<File> export(Shirt shirt, File folder, PictureWriter.Format format, boolean svg) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Cannot create the folder " + folder);
        }
        PatternSizes sizes = new PatternSizes();
        List<File> files = new ArrayList<>();
        int n = 1;
        for (Sticker s : shirt.getStickers()) {
            double cmWide = Sticker.BASE_WIDTH * s.getScale() * sizes.cmPerUnit(shirt.getSize());
            int wanted = (int) Math.round(cmWide / 2.54 * PRINT_DPI);
            boolean vector = ImageLoader.isVector(s.getImagePath());
            BufferedImage base = StickerImages.baseImage(s);
            if (base == null) {
                continue;
            }
            int px = vector || s instanceof com.clothcraft.model.TextSticker ? wanted : Math.min(wanted, base.getWidth());
            BufferedImage img = StickerImages.imageForWidth(s, px);
            if (img.getWidth() != px) {
                img = scale(img, px);
            }
            String name = String.format("%02d-%s-%s", n++, s.getArea().name().toLowerCase(),
                    s.getDisplayName().replaceAll("[^A-Za-z0-9_-]+", "_").replaceAll("^_+|_+$", ""));
            files.addAll(PictureWriter.write(img, folder, name.isEmpty() ? "print" : name, format));
            if (svg && vector && new File(s.getImagePath()).isFile()) {
                File out = new File(folder, name + ".svg");
                Files.copy(new File(s.getImagePath()).toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                files.add(out);
            }
        }
        return files;
    }

    private static BufferedImage scale(BufferedImage img, int width) {
        int h = Math.max(1, (int) Math.round((double) img.getHeight() * width / img.getWidth()));
        BufferedImage out = new BufferedImage(width, h, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(img, 0, 0, width, h, null);
        g.dispose();
        return out;
    }
}
