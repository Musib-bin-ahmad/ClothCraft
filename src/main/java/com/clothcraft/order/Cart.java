package com.clothcraft.order;

import com.clothcraft.model.Priceable;
import com.clothcraft.model.Shirt;
import com.clothcraft.service.PriceCalculator;
import com.clothcraft.service.VolumeDiscount;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The shopping cart: an ordered list of {@link OrderItem}s. */
public class Cart implements Priceable {

    private final List<OrderItem> items = new ArrayList<>();
    /** A total typed by the user, or null = calculated automatically. */
    private Double totalOverride;

    /**
     * Adds a copy of the design with the given unit price and quantity.
     *
     * @throws IllegalArgumentException if the quantity is below 1
     */
    public OrderItem add(Shirt design, double unitPrice, int quantity) {
        OrderItem item = new OrderItem(design, unitPrice, quantity);
        items.add(item);
        return item;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public OrderItem getItem(int index) {
        return items.get(index);
    }

    public void setQuantity(int index, int quantity) {
        items.get(index).setQuantity(quantity);
    }

    /** Changes the price of one shirt in a line (the total is then calculated from it). */
    public void setUnitPrice(int index, double unitPrice) {
        items.get(index).setUnitPrice(unitPrice);
    }

    public void remove(int index) {
        items.remove(index);
    }

    public int size() {
        return items.size();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public void clear() {
        items.clear();
        totalOverride = null;
    }

    /** Sum of all lines before the bulk discount. */
    public double getSubtotal() {
        return PriceCalculator.total(items);
    }

    /** Money saved with the bulk discount ({@link VolumeDiscount}). */
    public double getDiscount() {
        return VolumeDiscount.discount(getSubtotal(), getTotalQuantity());
    }

    /** Total worked out from the lines: subtotal minus the bulk discount. */
    public double getCalculatedPrice() {
        return PriceCalculator.round(getSubtotal() - getDiscount());
    }

    /** Total to pay: the user's own total if one was set, otherwise the calculated one. */
    @Override
    public double getPrice() {
        return totalOverride != null ? totalOverride : getCalculatedPrice();
    }

    /**
     * Sets your own total for the whole cart; {@code null} goes back to the calculated total.
     *
     * @throws IllegalArgumentException if the total is negative
     */
    public void setTotalOverride(Double total) {
        if (total != null && (total < 0 || total.isNaN() || total.isInfinite())) {
            throw new IllegalArgumentException("The total must not be negative");
        }
        totalOverride = total == null ? null : PriceCalculator.round(total);
    }

    public Double getTotalOverride() {
        return totalOverride;
    }

    public boolean hasTotalOverride() {
        return totalOverride != null;
    }

    /** Total number of shirts in the cart. */
    public int getTotalQuantity() {
        int sum = 0;
        for (OrderItem item : items) {
            sum += item.getQuantity();
        }
        return sum;
    }
}
