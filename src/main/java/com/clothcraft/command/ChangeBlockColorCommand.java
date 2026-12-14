package com.clothcraft.command;

import com.clothcraft.model.ColorZone;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

import java.util.Objects;

/**
 * Colour blocking: gives one zone of the shirt (sleeves, collar, cuffs or the bottom hem
 * strip) its own colour, or makes it follow the body colour again (null).
 */
public class ChangeBlockColorCommand implements Command {

    private final DesignModel model;
    private final ColorZone zone;
    private final Integer newRgb;
    private Integer oldRgb;

    public ChangeBlockColorCommand(DesignModel model, ColorZone zone, Integer rgb) {
        this.model = Objects.requireNonNull(model, "model");
        this.zone = Objects.requireNonNull(zone, "zone");
        this.newRgb = rgb == null ? null : rgb & 0xFFFFFF;
    }

    @Override
    public void execute() {
        Shirt shirt = model.getShirt();
        oldRgb = shirt.getZoneColorOverride(zone);
        shirt.setZoneColor(zone, newRgb);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        model.getShirt().setZoneColor(zone, oldRgb);
        model.fireDesignChanged();
    }

    @Override
    public String getName() {
        return "Change " + zone.getDisplayName().toLowerCase() + " colour";
    }
}
