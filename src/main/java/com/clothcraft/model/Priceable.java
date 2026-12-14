package com.clothcraft.model;

/**
 * Anything that has a price: a cart line, a whole cart or an order.
 */
public interface Priceable {

    /** Returns the price in euros. */
    double getPrice();
}
