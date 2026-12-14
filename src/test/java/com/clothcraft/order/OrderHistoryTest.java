package com.clothcraft.order;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.Shirt;
import com.clothcraft.model.SleeveType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderHistoryTest {

    @Test
    void placingAnOrderEmptiesTheCart() throws InvalidDesignException {
        OrderHistory history = new OrderHistory();
        Cart cart = new Cart();
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 2);
        cart.add(ShirtBuilder.defaultShirt(), 30.0, 1);

        Order order = history.placeOrder(cart);

        assertTrue(cart.isEmpty());
        assertEquals(1, history.size());
        assertEquals(1, order.getId());
        assertNotNull(order.getDate());
        assertEquals(2, order.getItems().size());
        assertEquals(3, order.getTotalQuantity());
        assertEquals(60.0, order.getPrice(), 0.001);
    }

    @Test
    void idsIncrease() throws InvalidDesignException {
        OrderHistory history = new OrderHistory();
        Cart cart = new Cart();
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 1);
        history.placeOrder(cart);
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 1);
        assertEquals(2, history.placeOrder(cart).getId());
    }

    @Test
    void emptyCartCannotBeOrdered() {
        assertThrows(IllegalStateException.class, () -> new OrderHistory().placeOrder(new Cart()));
    }

    @Test
    void invalidDesignIsNotOrderedAndCartIsKept() {
        Shirt shirt = ShirtBuilder.defaultShirt();
        Cart cart = new Cart();
        cart.add(shirt, 15.0, 1);
        // break the design rules directly (bypassing commands)
        Shirt inCart = cart.getItem(0).getDesign();
        inCart.setCollar(CollarType.POLO);
        inCart.setSleeves(SleeveType.SLEEVELESS);

        OrderHistory history = new OrderHistory();
        assertThrows(InvalidDesignException.class, () -> history.placeOrder(cart));
        assertEquals(1, cart.size());
        assertTrue(history.isEmpty());
    }

    @Test
    void ordersAreReadOnly() throws InvalidDesignException {
        OrderHistory history = new OrderHistory();
        Cart cart = new Cart();
        cart.add(ShirtBuilder.defaultShirt(), 15.0, 1);
        Order order = history.placeOrder(cart);
        assertThrows(UnsupportedOperationException.class, () -> history.getOrders().clear());
        assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
    }
}
