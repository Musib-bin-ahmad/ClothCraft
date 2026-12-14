package com.clothcraft.order;

import com.clothcraft.model.Priceable;
import com.clothcraft.service.PriceCalculator;
import com.clothcraft.service.VolumeDiscount;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A placed order. Orders never change after they are created. */
public class Order implements Priceable, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int id;
    private final LocalDateTime date;
    private final List<OrderItem> items;
    private final double total;

    public Order(int id, LocalDateTime date, List<OrderItem> items) {
        this(id, date, items, null);
    }

    /**
     * @param total the total to charge (e.g. a price the seller typed in), or null to calculate it
     *              from the lines minus the bulk discount
     */
    public Order(int id, LocalDateTime date, List<OrderItem> items, Double total) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("An order must contain at least one item");
        }
        this.id = id;
        this.date = date;
        this.items = new ArrayList<>();
        for (OrderItem item : items) {
            this.items.add(item.copy());
        }
        double subtotal = PriceCalculator.total(this.items);
        if (total != null && total < 0) {
            throw new IllegalArgumentException("The total must not be negative");
        }
        this.total = total != null ? PriceCalculator.round(total)
                : PriceCalculator.round(subtotal - VolumeDiscount.discount(subtotal, getTotalQuantity()));
    }

    public int getId() {
        return id;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public int getTotalQuantity() {
        int sum = 0;
        for (OrderItem item : items) {
            sum += item.getQuantity();
        }
        return sum;
    }

    /** Sum of the lines before the bulk discount. */
    public double getSubtotal() {
        return PriceCalculator.total(items);
    }

    /** Difference between the lines and the total (bulk discount or a price change; negative if raised). */
    public double getDiscount() {
        return PriceCalculator.round(getSubtotal() - total);
    }

    @Override
    public double getPrice() {
        return total;
    }
}
