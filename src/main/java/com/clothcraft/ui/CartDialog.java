package com.clothcraft.ui;

import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.model.DesignModel;
import com.clothcraft.order.Cart;
import com.clothcraft.order.Order;
import com.clothcraft.order.OrderHistory;
import com.clothcraft.service.PriceCalculator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * Shows the cart in a JTable. The user can change quantities (double-click the
 * quantity cell), remove rows and place the order.
 */
public class CartDialog extends JDialog {

    /** Called after an order was added to the history, so the caller can save it. */
    public interface OrderSaver {
        void save() throws SaveLoadException;
    }

    private final Cart cart;
    private final OrderHistory history;
    private final OrderSaver saver;
    private final CartTableModel tableModel;
    private final JTable table;
    private final JLabel totalLabel = new JLabel();
    private final JButton removeButton = new JButton("Remove selected");
    private final JButton orderButton = new JButton("Place order");
    private final JButton totalButton = new JButton("Change total\u2026");
    private final DesignModel previewModel;

    public CartDialog(JFrame owner, Cart cart, OrderHistory history, OrderSaver saver) {
        super(owner, "Cart", true);
        this.cart = cart;
        this.history = history;
        this.saver = saver;
        this.tableModel = new CartTableModel(cart);
        this.table = new JTable(tableModel);
        this.previewModel = new DesignModel(cart.getItem(0).getDesign());

        tableModel.setOnQuantityRejected(() -> JOptionPane.showMessageDialog(this,
                "The quantity must be at least 1.", "Invalid quantity", JOptionPane.WARNING_MESSAGE));
        tableModel.setOnPriceRejected(() -> JOptionPane.showMessageDialog(this,
                "Type a price of 0 or more, e.g. 19.99", "Invalid price", JOptionPane.WARNING_MESSAGE));
        tableModel.addTableModelListener(e -> updateState());

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(24);
        table.getColumnModel().getColumn(0).setMaxWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(380);
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                previewModel.setShirt(cart.getItem(row).getDesign());
            }
            removeButton.setEnabled(row >= 0);
        });

        ShirtCanvas preview = new ShirtCanvas(previewModel);
        preview.setPreferredSize(new Dimension(200, 240));
        preview.setBorder(BorderFactory.createTitledBorder("Selected design"));

        removeButton.addActionListener(e -> removeSelected());
        orderButton.addActionListener(e -> placeOrder());
        totalButton.setToolTipText("Type your own total for the whole order");
        totalButton.addActionListener(e -> changeTotal());
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());

        totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 16f));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(totalButton);
        buttons.add(removeButton);
        buttons.add(orderButton);
        buttons.add(close);
        JPanel south = new JPanel(new BorderLayout());
        south.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 6));
        south.add(totalLabel, BorderLayout.WEST);
        south.add(buttons, BorderLayout.EAST);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        content.add(new JScrollPane(table), BorderLayout.CENTER);
        content.add(preview, BorderLayout.EAST);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);

        table.setRowSelectionInterval(0, 0);
        updateState();
        setSize(900, 400);
        setLocationRelativeTo(owner);
    }

    private void removeSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        if (table.isEditing()) {
            table.getCellEditor().cancelCellEditing();
        }
        cart.remove(row);
        tableModel.fireTableDataChanged();
        if (!cart.isEmpty()) {
            int next = Math.min(row, cart.size() - 1);
            table.setRowSelectionInterval(next, next);
        }
    }

    /** Lets the user type their own total; an empty box goes back to the calculated price. */
    private void changeTotal() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        String current = PriceCalculator.format(cart.getPrice()).replaceAll("[^0-9.,]", "");
        Object answer = JOptionPane.showInputDialog(this,
                "<html>Total to charge for the whole order (calculated: <b>"
                        + PriceCalculator.format(cart.getCalculatedPrice()) + "</b>).<br>"
                        + "Leave it empty to use the calculated total again.<br>"
                        + "<small>To change the price of one shirt instead, double-click its unit price.</small></html>",
                "Change total", JOptionPane.PLAIN_MESSAGE, null, null, current);
        if (answer == null) {
            return; // cancelled
        }
        if (answer.toString().isBlank()) {
            cart.setTotalOverride(null);
        } else {
            Double total = CartTableModel.parsePrice(answer);
            if (total == null) {
                JOptionPane.showMessageDialog(this, "Type a total of 0 or more, e.g. 49.90",
                        "Invalid total", JOptionPane.WARNING_MESSAGE);
                return;
            }
            cart.setTotalOverride(total);
        }
        updateState();
    }

    private void placeOrder() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        int answer = JOptionPane.showConfirmDialog(this,
                String.format("Place an order for %d shirt(s), total %s?",
                        cart.getTotalQuantity(), PriceCalculator.format(cart.getPrice())),
                "Place order", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return; // cancel: nothing changes
        }
        Order order;
        try {
            order = history.placeOrder(cart);
        } catch (InvalidDesignException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid design", JOptionPane.ERROR_MESSAGE);
            return;
        }
        tableModel.fireTableDataChanged();
        try {
            saver.save();
        } catch (SaveLoadException e) {
            JOptionPane.showMessageDialog(this, "The order was placed but the history could not be saved:\n"
                    + e.getMessage(), "Save error", JOptionPane.WARNING_MESSAGE);
        }
        JOptionPane.showMessageDialog(this, String.format("Order #%d placed. Total: %s",
                order.getId(), PriceCalculator.format(order.getPrice())), "Thank you",
                JOptionPane.INFORMATION_MESSAGE);
        dispose();
    }

    private void updateState() {
        String saved = cart.hasTotalOverride()
                ? "   ·   your price (calculated " + PriceCalculator.format(cart.getCalculatedPrice()) + ")"
                : cart.getDiscount() > 0 ? "   ·   bulk discount −" + PriceCalculator.format(cart.getDiscount()) : "";
        String hint = com.clothcraft.service.VolumeDiscount.hint(cart.getTotalQuantity());
        totalLabel.setText("<html>Total: " + PriceCalculator.format(cart.getPrice())
                + "   (" + cart.getTotalQuantity() + " shirt(s))" + saved
                + (hint == null || cart.isEmpty() ? "" : "<br><font size='-1' color='#C4B5FD'>" + hint + "</font>") + "</html>");
        orderButton.setEnabled(!cart.isEmpty());
        totalButton.setEnabled(!cart.isEmpty());
        removeButton.setEnabled(!cart.isEmpty() && table.getSelectedRow() >= 0);
    }
}
