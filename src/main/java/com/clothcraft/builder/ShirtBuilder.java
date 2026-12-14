package com.clothcraft.builder;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.fabric.Fabric;
import com.clothcraft.fabric.FabricRegistry;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * Builder pattern: configures a shirt step by step and only creates it if the
 * combination is valid. Every option has a sensible default, so
 * {@code new ShirtBuilder().build()} gives a plain white cotton T-shirt.
 *
 * <pre>
 * Shirt shirt = new ShirtBuilder()
 *         .collar(CollarType.POLO)
 *         .sleeves(SleeveType.SHORT)
 *         .fabric(new Linen())
 *         .color(0x1E90FF)
 *         .size(Size.L)
 *         .build();
 * </pre>
 */
public class ShirtBuilder {

    public static final int DEFAULT_COLOR = 0xFFFFFF;

    private CollarType collar = CollarType.ROUND;
    private SleeveType sleeves = SleeveType.SHORT;
    private Fabric fabric = FabricRegistry.getDefault();
    private int colorRgb = DEFAULT_COLOR;
    private PocketOption pocket = PocketOption.NONE;
    private Size size = Size.M;
    private final List<Sticker> stickers = new ArrayList<>();
    private final DesignValidator validator = new DesignValidator();

    public ShirtBuilder collar(CollarType collar) {
        this.collar = collar;
        return this;
    }

    public ShirtBuilder sleeves(SleeveType sleeves) {
        this.sleeves = sleeves;
        return this;
    }

    public ShirtBuilder fabric(Fabric fabric) {
        this.fabric = fabric;
        return this;
    }

    public ShirtBuilder color(int rgb) {
        this.colorRgb = rgb;
        return this;
    }

    public ShirtBuilder pocket(PocketOption pocket) {
        this.pocket = pocket;
        return this;
    }

    public ShirtBuilder size(Size size) {
        this.size = size;
        return this;
    }

    public ShirtBuilder addSticker(Sticker sticker) {
        this.stickers.add(sticker);
        return this;
    }

    /**
     * Creates the shirt.
     *
     * @throws InvalidDesignException if the chosen options break a design rule
     */
    public Shirt build() throws InvalidDesignException {
        Shirt shirt = new Shirt(collar, sleeves, fabric, colorRgb, pocket, size);
        for (Sticker s : stickers) {
            shirt.addSticker(s.copy());
        }
        validator.validate(shirt);
        return shirt;
    }

    /** The default design used for File / New. It is always valid. */
    public static Shirt defaultShirt() {
        try {
            return new ShirtBuilder().build();
        } catch (InvalidDesignException e) {
            throw new IllegalStateException("The default shirt must be valid", e);
        }
    }
}
