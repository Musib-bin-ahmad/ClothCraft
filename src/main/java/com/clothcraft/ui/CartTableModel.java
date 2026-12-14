package com.clothcraft.ui;

import com.clothcraft.order.Cart;
import com.clothcraft.order.OrderItem;
import com.clothcraft.service.PriceCalculator;

import javax.swing.table.AbstractTableModel;

/** Table model of the cart. The unit price and the quantity can be edited. */
public class CartTableModel extends AbstractTableModel {

    private static final String[] COLUMNS = {"#", "Design", "Unit price", "Quantity", "Line total"};
    static final int PRICE_COLUMN = 2;
    static final int QUANTITY_COLUMN = 3;

    private final Cart cart;
    private Runnable onQuantityRejected = () -> { };
    private Runnable onPriceRejected = () -> { };

    public void setOnPriceRejected(Runnable onPriceRejected) {
        this.onPriceRejected = onPriceRejected;
    }

    public CartTableModel(Cart cart) {
        this.cart = cart;
    }

    public void setOnQuantityRejected(Runnable onQuantityRejected) {
        this.onQuantityRejected = onQuantityRejected;
    }

    @Override
    public int getRowCount() {
        return cart.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return switch (column) {
            case 0, QUANTITY_COLUMN -> Integer.class;
            default -> String.class;
        };
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return column == QUANTITY_COLUMN || column == PRICE_COLUMN;
    }

    @Override
    public Object getValueAt(int row, int column) {
        OrderItem item = cart.getItem(row);
        return switch (column) {
            case 0 -> row + 1;
            case 1 -> item.getDesign().getShortDescription();
            case 2 -> PriceCalculator.format(item.getUnitPrice());
            case QUANTITY_COLUMN -> item.getQuantity();
            default -> PriceCalculator.format(item.getPrice());
        };
    }

    @Override
    public void setValueAt(Object value, int row, int column) {
        if (column == PRICE_COLUMN) {
            Double price = parsePrice(value);
            if (price == null) {
                onPriceRejected.run();
                return;
            }
            cart.setUnitPrice(row, price);
            fireTableRowsUpdated(row, row);
            return;
        }
        if (column != QUANTITY_COLUMN || !(value instanceof Integer quantity)) {
            return;
        }
        if (quantity < 1) {
            onQuantityRejected.run();
            return;
        }
        cart.setQuantity(row, quantity);
        fireTableRowsUpdated(row, row);
    }

    /** Reads a price like "19.99", "19,99" or "€ 19.99"; null if it is not a valid price. */
    static Double parsePrice(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().replaceAll("[^0-9.,-]", "").replace(',', '.');
        try {
            double price = Double.parseDouble(text);
            return price < 0 || Double.isNaN(price) || Double.isInfinite(price) ? null : price;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
