package com.clothcraft.command;

import com.clothcraft.model.Size;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the size of the shirt. */
public class ChangeSizeCommand extends ChangePropertyCommand<Size> {

    public ChangeSizeCommand(DesignModel model, Size size) {
        super(model, size);
    }

    @Override
    protected Size get(Shirt shirt) {
        return shirt.getSize();
    }

    @Override
    protected void set(Shirt shirt, Size value) {
        shirt.setSize(value);
    }

    @Override
    public String getName() {
        return "Change size";
    }
}
