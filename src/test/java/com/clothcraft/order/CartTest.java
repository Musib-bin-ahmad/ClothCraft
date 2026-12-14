package com.clothcraft.order;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.CollarType;
import com.clothcraft.model.Shirt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CartTest {

    private Cart cart;
    private Shirt shirt;

    @BeforeEach
    void setUp() {
        cart = new Cart();
        shirt = ShirtBuilder.defaultShirt();
    }

    @Test
    void newCartIsEmpty() {
        assertTrue(cart.isEmpty());
        assertEquals(0.0, cart.getPrice(), 0.001);
    }

    @Test
    void addAndTotal() {
        cart.add(shirt, 15.0, 2);
        cart.add(shirt, 20.5, 1);
        assertEquals(2, cart.size());
        assertEquals(3, cart.getTotalQuantity());
        assertEquals(50.5, cart.getPrice(), 0.001);
    }

    @Test
    void cartStoresACopyOfTheDesign() {
        cart.add(shirt, 15.0, 1);
        shirt.setCollar(CollarType.POLO); // later edit in the customizer
        assertEquals(CollarType.ROUND, cart.getItem(0).getDesign().getCollar());
        assertNotSame(shirt, cart.getItem(0).getDesign());
    }

    @Test
    void quantityBelowOneIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> cart.add(shirt, 15.0, 0));
        assertTrue(cart.isEmpty());
        cart.add(shirt, 15.0, 1);
        assertThrows(IllegalArgumentException.class, () -> cart.setQuantity(0, -3));
        assertEquals(1, cart.getItem(0).getQuantity());
    }

    @Test
    void changeQuantityUpdatesTotal() {
        cart.add(shirt, 12.25, 1);
        cart.setQuantity(0, 4);
        assertEquals(49.0, cart.getPrice(), 0.001);
    }

    @Test
    void removeAndClear() {
        cart.add(shirt, 10, 1);
        cart.add(shirt, 20, 1);
        cart.remove(0);
        assertEquals(20, cart.getPrice(), 0.001);
        cart.clear();
        assertTrue(cart.isEmpty());
    }
}
