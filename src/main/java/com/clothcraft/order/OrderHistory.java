package com.clothcraft.order;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.service.DesignValidator;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** All orders placed so far. The whole history is saved with Java serialization. */
public class OrderHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final List<Order> orders = new ArrayList<>();
    private int nextId = 1;

    /**
     * Turns the content of the cart into a new order, adds it to the history and
     * empties the cart. Every design is validated first.
     *
     * @throws IllegalStateException  if the cart is empty
     * @throws InvalidDesignException if a design in the cart is invalid (the cart is kept)
     */
    public Order placeOrder(Cart cart) throws InvalidDesignException {
        if (cart == null || cart.isEmpty()) {
            throw new IllegalStateException("The cart is empty");
        }
        DesignValidator validator = new DesignValidator();
        for (OrderItem item : cart.getItems()) {
            validator.validate(item.getDesign());
        }
        Order order = new Order(nextId++, LocalDateTime.now(), cart.getItems(), cart.getTotalOverride());
        orders.add(order);
        cart.clear();
        return order;
    }

    public List<Order> getOrders() {
        return Collections.unmodifiableList(orders);
    }

    public int size() {
        return orders.size();
    }

    public boolean isEmpty() {
        return orders.isEmpty();
    }
}
