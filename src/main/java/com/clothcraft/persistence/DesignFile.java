package com.clothcraft.persistence;

import com.clothcraft.model.Shirt;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a .ccd file contains: the design and a copy of every picture it uses (uploads,
 * AI pictures, vector files). So a design opens with its pictures also on another
 * computer, e.g. when it is sent by e-mail. Built-in graphics and text are not copied.
 */
public final class DesignFile implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Shirt design;
    /** Original path of a picture → its bytes. */
    private final LinkedHashMap<String, byte[]> images;

    public DesignFile(Shirt design, Map<String, byte[]> images) {
        this.design = design;
        this.images = new LinkedHashMap<>(images);
    }

    public Shirt getDesign() {
        return design;
    }

    public Map<String, byte[]> getImages() {
        return images;
    }
}
