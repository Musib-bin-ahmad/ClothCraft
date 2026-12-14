package com.clothcraft.service;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.order.Cart;
import com.clothcraft.order.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VolumeDiscountTest {

    @Test
    void tiers() {
        assertEquals(0, VolumeDiscount.rate(9), 1e-9);
        assertEquals(0.05, VolumeDiscount.rate(10), 1e-9);
        assertEquals(0.10, VolumeDiscount.rate(25), 1e-9);
        assertEquals(0.15, VolumeDiscount.rate(99), 1e-9);
        assertEquals(0.20, VolumeDiscount.rate(500), 1e-9);
    }

    @Test
    void hintTellsHowManyMore() {
        assertEquals("Add 3 more shirts to save 5 %", VolumeDiscount.hint(7));
        assertEquals("Add 1 more shirt to save 10 %", VolumeDiscount.hint(24));
        assertNull(VolumeDiscount.hint(100));
    }

    @Test
    void cartAndOrderUseTheDiscount() {
        Cart cart = new Cart();
        cart.add(ShirtBuilder.defaultShirt(), 10.0, 6);
        cart.add(ShirtBuilder.defaultShirt(), 20.0, 4);
        assertEquals(140.0, cart.getSubtotal(), 0.001);
        assertEquals(7.0, cart.getDiscount(), 0.001);
        assertEquals(133.0, cart.getPrice(), 0.001);
        Order order = new Order(1, LocalDateTime.now(), cart.getItems());
        assertEquals(133.0, order.getPrice(), 0.001);
        assertEquals(7.0, order.getDiscount(), 0.001);
    }
}
