package com.clothcraft.command;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;
import com.clothcraft.service.DesignValidator;

import java.util.Objects;

/**
 * Base class for commands that replace one property of the shirt (collar, sleeves,
 * fabric, color, pocket, size) with a new value.
 * <p>
 * Before the change is applied, it is tried on a copy of the shirt and the copy is
 * validated. So an invalid combination is rejected and the previous design is kept.
 *
 * @param <T> type of the property
 */
public abstract class ChangePropertyCommand<T> implements Command {

    private static final DesignValidator VALIDATOR = new DesignValidator();

    protected final DesignModel model;
    private final T newValue;
    private T oldValue;

    protected ChangePropertyCommand(DesignModel model, T newValue) {
        this.model = Objects.requireNonNull(model, "model");
        this.newValue = Objects.requireNonNull(newValue, "newValue");
    }

    /** Reads the current value of the property. */
    protected abstract T get(Shirt shirt);

    /** Writes the property. */
    protected abstract void set(Shirt shirt, T value);

    @Override
    public void execute() throws InvalidDesignException {
        Shirt shirt = model.getShirt();
        Shirt candidate = shirt.copy();
        set(candidate, newValue);
        VALIDATOR.validate(candidate);

        oldValue = get(shirt);
        set(shirt, newValue);
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        set(model.getShirt(), oldValue);
        model.fireDesignChanged();
    }

    public T getNewValue() {
        return newValue;
    }

    public T getOldValue() {
        return oldValue;
    }
}
