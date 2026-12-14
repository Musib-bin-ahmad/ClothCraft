package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

import java.util.Objects;

/** Replaces the whole design with another one (e.g. a design idea); undo brings the old one back. */
public class ApplyDesignCommand implements Command {

    private final DesignModel model;
    private final Shirt design;
    private Shirt previous;

    public ApplyDesignCommand(DesignModel model, Shirt design) {
        this.model = Objects.requireNonNull(model, "model");
        this.design = Objects.requireNonNull(design, "design");
    }

    @Override
    public void execute() {
        previous = model.getShirt();
        model.setShirt(design);
    }

    @Override
    public void undo() {
        model.setShirt(previous);
    }

    @Override
    public String getName() {
        return "Apply design idea";
    }
}
