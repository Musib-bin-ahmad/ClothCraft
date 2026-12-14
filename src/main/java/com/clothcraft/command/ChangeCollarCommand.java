package com.clothcraft.command;

import com.clothcraft.model.CollarType;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the collar of the shirt. */
public class ChangeCollarCommand extends ChangePropertyCommand<CollarType> {

    public ChangeCollarCommand(DesignModel model, CollarType collar) {
        super(model, collar);
    }

    @Override
    protected CollarType get(Shirt shirt) {
        return shirt.getCollar();
    }

    @Override
    protected void set(Shirt shirt, CollarType value) {
        shirt.setCollar(value);
    }

    @Override
    public String getName() {
        return "Change collar";
    }
}
