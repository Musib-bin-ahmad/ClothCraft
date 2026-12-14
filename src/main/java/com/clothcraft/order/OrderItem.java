package com.clothcraft.order;

import com.clothcraft.model.Priceable;
import com.clothcraft.model.Shirt;
import com.clothcraft.service.PriceCalculator;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * One line of the cart or of an order: a copy of a design, its unit price at the
 * time it was added, and a quantity. The design is copied so that later edits in
 * the customizer do not change what is already in the cart.
 */
public class OrderItem implements Priceable, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Shirt design;
    private double unitPrice;
    private int quantity;

    public OrderItem(Shirt design, double unitPrice, int quantity) {
        this.design = Objects.requireNonNull(design, "design").copy();
        if (unitPrice < 0) {
            throw new IllegalArgumentException("Unit price must not be negative");
        }
        this.unitPrice = unitPrice;
        setQuantity(quantity);
    }

    public Shirt getDesign() {
        return design;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    /** Lets the seller type their own price for one shirt. */
    public void setUnitPrice(double unitPrice) {
        if (unitPrice < 0 || Double.isNaN(unitPrice) || Double.isInfinite(unitPrice)) {
            throw new IllegalArgumentException("Unit price must not be negative");
        }
        this.unitPrice = PriceCalculator.round(unitPrice);
    }

    public int getQuantity() {
        return quantity;
    }

    public final void setQuantity(int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("Quantity must be at least 1");
        }
        this.quantity = quantity;
    }

    /** Line total = unit price * quantity. */
    @Override
    public double getPrice() {
        return PriceCalculator.round(unitPrice * quantity);
    }

    /** A copy of this line (used when the cart becomes an order). */
    public OrderItem copy() {
        return new OrderItem(design, unitPrice, quantity);
    }
}
