package com.clothcraft.ui;

import com.clothcraft.builder.ShirtBuilder;
import com.clothcraft.model.DesignModel;
import com.clothcraft.order.Order;
import com.clothcraft.order.OrderHistory;
import com.clothcraft.order.OrderItem;
import com.clothcraft.service.PriceCalculator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Lists the past orders; selecting an order shows its items and a preview. */
public class OrderHistoryDialog extends JDialog {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ItemsTableModel itemsModel = new ItemsTableModel();
    private final DesignModel previewModel = new DesignModel(ShirtBuilder.defaultShirt());

    public OrderHistoryDialog(JFrame owner, OrderHistory history) {
        super(owner, "Order history", true);
        List<Order> orders = history.getOrders();

        JTable ordersTable = new JTable(new AbstractTableModel() {
            private final String[] columns = {"Order", "Date", "Shirts", "Total"};

            @Override
            public int getRowCount() {
                return orders.size();
            }

            @Override
            public int getColumnCount() {
                return columns.length;
            }

            @Override
            public String getColumnName(int c) {
                return columns[c];
            }

            @Override
            public Object getValueAt(int row, int c) {
                Order o = orders.get(row);
                return switch (c) {
                    case 0 -> "#" + o.getId();
                    case 1 -> o.getDate().format(DATE_FORMAT);
                    case 2 -> o.getTotalQuantity();
                    default -> PriceCalculator.format(o.getPrice());
                };
            }
        });
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersTable.setRowHeight(22);

        JTable itemsTable = new JTable(itemsModel);
        itemsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        itemsTable.setRowHeight(22);
        itemsTable.getColumnModel().getColumn(0).setPreferredWidth(380);

        ordersTable.getSelectionModel().addListSelectionListener(e -> {
            int row = ordersTable.getSelectedRow();
            itemsModel.setItems(row >= 0 ? orders.get(row).getItems() : List.of());
            if (itemsModel.getRowCount() > 0) {
                itemsTable.setRowSelectionInterval(0, 0);
            }
        });
        itemsTable.getSelectionModel().addListSelectionListener(e -> {
            int row = itemsTable.getSelectedRow();
            if (row >= 0) {
                previewModel.setShirt(itemsModel.getItem(row).getDesign());
            }
        });

        ShirtCanvas preview = new ShirtCanvas(previewModel);
        preview.setPreferredSize(new Dimension(200, 240));
        preview.setBorder(BorderFactory.createTitledBorder("Design"));

        JScrollPane top = new JScrollPane(ordersTable);
        top.setBorder(BorderFactory.createTitledBorder("Orders"));
        JScrollPane bottom = new JScrollPane(itemsTable);
        bottom.setBorder(BorderFactory.createTitledBorder("Items of the selected order"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom);
        split.setResizeWeight(0.5);

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(close);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
        content.add(split, BorderLayout.CENTER);
        content.add(preview, BorderLayout.EAST);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);

        if (!orders.isEmpty()) {
            ordersTable.setRowSelectionInterval(orders.size() - 1, orders.size() - 1);
        }
        setSize(900, 500);
        setLocationRelativeTo(owner);
    }

    /** Items of one order. */
    private static class ItemsTableModel extends AbstractTableModel {
        private final String[] columns = {"Design", "Unit price", "Quantity", "Line total"};
        private List<OrderItem> items = List.of();

        void setItems(List<OrderItem> items) {
            this.items = items;
            fireTableDataChanged();
        }

        OrderItem getItem(int row) {
            return items.get(row);
        }

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int c) {
            return columns[c];
        }

        @Override
        public Object getValueAt(int row, int c) {
            OrderItem item = items.get(row);
            return switch (c) {
                case 0 -> item.getDesign().getShortDescription();
                case 1 -> PriceCalculator.format(item.getUnitPrice());
                case 2 -> item.getQuantity();
                default -> PriceCalculator.format(item.getPrice());
            };
        }
    }
}
