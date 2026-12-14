package com.clothcraft.fabric;

import java.io.Serial;

/**
 * Shared code for the concrete fabrics. Fabrics have no state, so two fabrics are
 * equal exactly when they are of the same class. This matters after loading a saved
 * design: the loaded Cotton object must equal the Cotton in the combo box.
 */
public abstract class AbstractFabric implements Fabric {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String name;
    private final double priceMultiplier;

    protected AbstractFabric(String name, double priceMultiplier) {
        this.name = name;
        this.priceMultiplier = priceMultiplier;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public double getPriceMultiplier() {
        return priceMultiplier;
    }

    @Override
    public boolean equals(Object o) {
        return o != null && o.getClass() == getClass();
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
