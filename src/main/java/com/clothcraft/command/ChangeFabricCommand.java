package com.clothcraft.command;

import com.clothcraft.fabric.Fabric;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the fabric of the shirt. */
public class ChangeFabricCommand extends ChangePropertyCommand<Fabric> {

    public ChangeFabricCommand(DesignModel model, Fabric fabric) {
        super(model, fabric);
    }

    @Override
    protected Fabric get(Shirt shirt) {
        return shirt.getFabric();
    }

    @Override
    protected void set(Shirt shirt, Fabric value) {
        shirt.setFabric(value);
    }

    @Override
    public String getName() {
        return "Change fabric";
    }
}
