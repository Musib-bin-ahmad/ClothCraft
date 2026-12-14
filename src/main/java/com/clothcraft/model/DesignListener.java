package com.clothcraft.model;

/**
 * Observer interface (MVC): implemented by the views that must react when the
 * current design changes (preview, price label, option controls).
 */
@FunctionalInterface
public interface DesignListener {

    void designChanged(Shirt shirt);
}
