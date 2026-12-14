package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the color of the shirt (RGB integer, e.g. 0xFF0000 for red). */
public class ChangeColorCommand extends ChangePropertyCommand<Integer> {

    public ChangeColorCommand(DesignModel model, int rgb) {
        super(model, rgb & 0xFFFFFF);
    }

    @Override
    protected Integer get(Shirt shirt) {
        return shirt.getColorRgb();
    }

    @Override
    protected void set(Shirt shirt, Integer value) {
        shirt.setColorRgb(value);
    }

    @Override
    public String getName() {
        return "Change color";
    }
}
