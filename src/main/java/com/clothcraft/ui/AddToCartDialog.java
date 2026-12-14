package com.clothcraft.ui;

import com.clothcraft.model.Shirt;
import com.clothcraft.model.Size;
import com.clothcraft.order.Cart;
import com.clothcraft.service.DesignValidator;
import com.clothcraft.service.PriceCalculator;
import com.clothcraft.service.VolumeDiscount;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.EnumMap;
import java.util.Map;

/**
 * Add to cart with a size breakdown, like team orders in print shops: one design, how many
 * of every size. Bigger sizes cost a little more, and the bulk discount of the whole cart
 * is shown live ("Add 3 more shirts to save 10 %").
 */
public class AddToCartDialog extends JDialog {

    private final Shirt design;
    private final Cart cart;
    private final PriceCalculator calculator = new PriceCalculator();
    private final Map<Size, JSpinner> spinners = new EnumMap<>(Size.class);
    private final Map<Size, JLabel> lineTotals = new EnumMap<>(Size.class);
    private final JLabel subtotal = new JLabel();
    private final JLabel discount = new JLabel();
    private final JLabel total = new JLabel();
    private final JLabel hint = Theme.muted(" ");
    private final FlatButton add = new FlatButton("Add to cart", FlatButton.Style.ACCENT);
    private int added;

    public AddToCartDialog(Window owner, Shirt design, Cart cart) {
        super(owner, "Add to cart", ModalityType.APPLICATION_MODAL);
        this.design = design;
        this.cart = cart;

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        String[] heads = {"Size", "Price each", "Quantity", "Line total"};
        for (int i = 0; i < heads.length; i++) {
            c.gridx = i;
            JLabel h = Theme.muted(heads[i]);
            grid.add(h, c);
        }
        for (Size size : Size.values()) {
            c.gridy++;
            c.gridx = 0;
            JLabel s = new JLabel(size.name());
            s.setFont(Theme.BOLD);
            s.setForeground(Theme.TEXT);
            grid.add(s, c);
            c.gridx = 1;
            JLabel unit = new JLabel(PriceCalculator.format(price(size)));
            unit.setForeground(Theme.TEXT);
            grid.add(unit, c);
            c.gridx = 2;
            JSpinner spinner = new JSpinner(new SpinnerNumberModel(size == design.getSize() ? 1 : 0, 0, 999, 1));
            spinner.addChangeListener(e -> refresh());
            spinners.put(size, spinner);
            grid.add(spinner, c);
            c.gridx = 3;
            JLabel line = new JLabel();
            line.setForeground(Theme.TEXT);
            lineTotals.put(size, line);
            grid.add(line, c);
        }

        JPanel sums = new JPanel(new GridBagLayout());
        sums.setOpaque(false);
        GridBagConstraints s = new GridBagConstraints();
        s.insets = new Insets(2, 6, 2, 6);
        s.anchor = GridBagConstraints.EAST;
        s.gridy = 0;
        addSum(sums, s, "Subtotal", subtotal);
        addSum(sums, s, "Bulk discount (whole cart)", discount);
        addSum(sums, s, "Total", total);
        total.setFont(Theme.BOLD.deriveFont(16f));
        discount.setForeground(new Color(0x4ADE80));

        JLabel tiers = Theme.muted("<html>Bulk discount for the whole cart: 10+ shirts 5 % · 25+ 10 % · 50+ 15 % · 100+ 20 %</html>");
        hint.setForeground(Theme.ACCENT_TEXT);

        FlatButton cancel = new FlatButton("Cancel", FlatButton.Style.GHOST);
        cancel.addActionListener(e -> dispose());
        add.addActionListener(e -> addAll());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(add);

        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(sums, BorderLayout.NORTH);
        JPanel info = new JPanel(new BorderLayout(0, 4));
        info.setOpaque(false);
        info.add(hint, BorderLayout.NORTH);
        info.add(tiers, BorderLayout.CENTER);
        south.add(info, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.SOUTH);

        JLabel title = new JLabel("How many of each size?");
        title.setFont(Theme.SECTION.deriveFont(16f));
        title.setForeground(Theme.TEXT);
        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBackground(Theme.LIGHT_BG);
        content.setBorder(BorderFactory.createEmptyBorder(18, 18, 14, 18));
        content.add(title, BorderLayout.NORTH);
        content.add(grid, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);
        refresh();
        pack();
        setLocationRelativeTo(owner);
    }

    private static void addSum(JPanel p, GridBagConstraints c, String name, JLabel value) {
        c.gridx = 0;
        JLabel l = Theme.muted(name);
        p.add(l, c);
        c.gridx = 1;
        value.setForeground(Theme.TEXT);
        p.add(value, c);
        c.gridy++;
    }

    /** The design in another size. */
    private Shirt inSize(Size size) {
        Shirt copy = design.copy();
        copy.setSize(size);
        return copy;
    }

    private double price(Size size) {
        return calculator.calculate(inSize(size));
    }

    private int quantity(Size size) {
        return (Integer) spinners.get(size).getValue();
    }

    private void refresh() {
        double sub = 0;
        int qty = 0;
        for (Size size : Size.values()) {
            int q = quantity(size);
            double line = PriceCalculator.round(price(size) * q);
            lineTotals.get(size).setText(q == 0 ? "–" : PriceCalculator.format(line));
            sub += line;
            qty += q;
        }
        // the discount depends on everything in the cart, not only these shirts
        double cartSub = cart.getSubtotal() + sub;
        int cartQty = cart.getTotalQuantity() + qty;
        double disc = VolumeDiscount.discount(cartSub, cartQty);
        subtotal.setText(PriceCalculator.format(PriceCalculator.round(sub)) + (cart.isEmpty() ? ""
                : "  (cart: " + PriceCalculator.format(PriceCalculator.round(cartSub)) + ")"));
        discount.setText(disc == 0 ? "–" : "−" + PriceCalculator.format(disc)
                + " (" + Math.round(VolumeDiscount.rate(cartQty) * 100) + " %)");
        total.setText(PriceCalculator.format(PriceCalculator.round(cartSub - disc)) + (cart.isEmpty() ? "" : " for the cart"));
        String h = VolumeDiscount.hint(cartQty);
        hint.setText(h == null ? "You get the biggest bulk discount." : h);
        add.setEnabled(qty > 0);
    }

    private void addAll() {
        DesignValidator validator = new DesignValidator();
        for (Size size : Size.values()) {
            int q = quantity(size);
            if (q > 0) {
                Shirt s = inSize(size);
                if (!validator.isValid(s)) {
                    continue;
                }
                cart.add(s, calculator.calculate(s), q);
                added += q;
            }
        }
        dispose();
    }

    /** How many shirts were added (0 if cancelled). */
    public int getAdded() {
        return added;
    }
}
