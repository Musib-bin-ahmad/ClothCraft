package com.clothcraft.service;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.fabric.Silk;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.PocketOption;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

/**
 * Checks the design rules of a shirt. It is used by the builder (when a shirt is
 * created), by the commands (before a change is applied), and before adding a design
 * to the cart or placing an order.
 * <p>
 * Rules:
 * <ul>
 *     <li>every option (collar, sleeves, fabric, pocket, size) must be set;</li>
 *     <li>a polo collar needs sleeves (no sleeveless polo shirts);</li>
 *     <li>silk shirts can have at most one pocket (pockets on both sides pull the thin fabric);</li>
 *     <li>at most {@link #MAX_STICKERS} prints (graphics and text);</li>
 *     <li>each print must lie inside its print area (front, back, sleeve);</li>
 *     <li>sleeve prints need sleeves.</li>
 * </ul>
 */
public class DesignValidator {

    public static final int MAX_STICKERS = 12;

    public void validate(Shirt shirt) throws InvalidDesignException {
        if (shirt == null) {
            throw new InvalidDesignException("There is no design.");
        }
        if (shirt.getCollar() == null || shirt.getSleeves() == null || shirt.getFabric() == null
                || shirt.getPocket() == null || shirt.getSize() == null) {
            throw new InvalidDesignException("Every option (collar, sleeves, fabric, pocket, size) must be chosen.");
        }
        if (shirt.getCollar() == CollarType.POLO && shirt.getSleeves() == SleeveType.SLEEVELESS) {
            throw new InvalidDesignException("A polo collar cannot be combined with a sleeveless shirt.");
        }
        if (shirt.getFabric() instanceof Silk && shirt.getPocket() == PocketOption.BOTH) {
            throw new InvalidDesignException("Silk shirts can have at most one pocket.");
        }
        if (shirt.getStickers().size() > MAX_STICKERS) {
            throw new InvalidDesignException("A shirt can have at most " + MAX_STICKERS + " stickers.");
        }
        for (Sticker s : shirt.getStickers()) {
            if (!s.getArea().contains(s.getX(), s.getY())) {
                throw new InvalidDesignException("A print is outside the printable area of the shirt.");
            }
            if (s.getArea().isSleeve() && shirt.getSleeves() == SleeveType.SLEEVELESS) {
                throw new InvalidDesignException("A sleeveless shirt cannot have sleeve prints. "
                        + "Remove the prints from the sleeves first.");
            }
            if (s instanceof TextSticker t && t.getText().length() > TextSticker.MAX_LENGTH) {
                throw new InvalidDesignException("A text layer can be at most " + TextSticker.MAX_LENGTH + " characters long.");
            }
        }
    }

    /** Convenience method: true if {@link #validate(Shirt)} would not throw. */
    public boolean isValid(Shirt shirt) {
        try {
            validate(shirt);
            return true;
        } catch (InvalidDesignException e) {
            return false;
        }
    }
}
