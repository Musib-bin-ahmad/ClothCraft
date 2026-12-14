package com.clothcraft.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The "model" of MVC: holds the shirt currently being edited and notifies the
 * registered listeners whenever it changes. Commands change the shirt and then call
 * {@link #fireDesignChanged()}; File / New and File / Open replace the whole shirt
 * with {@link #setShirt(Shirt)}.
 */
public class DesignModel {

    private Shirt shirt;
    private final List<DesignListener> listeners = new ArrayList<>();

    public DesignModel(Shirt shirt) {
        this.shirt = Objects.requireNonNull(shirt, "shirt");
    }

    public Shirt getShirt() {
        return shirt;
    }

    public void setShirt(Shirt shirt) {
        this.shirt = Objects.requireNonNull(shirt, "shirt");
        fireDesignChanged();
    }

    public void addListener(DesignListener listener) {
        listeners.add(listener);
    }

    public void removeListener(DesignListener listener) {
        listeners.remove(listener);
    }

    public void fireDesignChanged() {
        // iterate over a copy so a listener may (un)register listeners safely
        for (DesignListener l : new ArrayList<>(listeners)) {
            l.designChanged(shirt);
        }
    }
}
