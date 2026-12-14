package com.clothcraft.command;

import com.clothcraft.model.SleeveType;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

/** Changes the sleeves of the shirt. */
public class ChangeSleevesCommand extends ChangePropertyCommand<SleeveType> {

    public ChangeSleevesCommand(DesignModel model, SleeveType sleeves) {
        super(model, sleeves);
    }

    @Override
    protected SleeveType get(Shirt shirt) {
        return shirt.getSleeves();
    }

    @Override
    protected void set(Shirt shirt, SleeveType value) {
        shirt.setSleeves(value);
    }

    @Override
    public String getName() {
        return "Change sleeves";
    }
}
