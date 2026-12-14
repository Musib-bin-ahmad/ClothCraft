package com.clothcraft.command;

import com.clothcraft.model.PocketOption;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the pocket of the shirt. */
public class ChangePocketCommand extends ChangePropertyCommand<PocketOption> {

    public ChangePocketCommand(DesignModel model, PocketOption pocket) {
        super(model, pocket);
    }

    @Override
    protected PocketOption get(Shirt shirt) {
        return shirt.getPocket();
    }

    @Override
    protected void set(Shirt shirt, PocketOption value) {
        shirt.setPocket(value);
    }

    @Override
    public String getName() {
        return "Change pocket";
    }
}
