package com.clothcraft.ui;

import com.clothcraft.model.Shirt;
import com.clothcraft.service.PriceCalculator;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.Locale;

/** Live price with a short breakdown, and the main "Add to cart" button. */
public class PriceCard extends JPanel {

    private final PriceCalculator calculator = new PriceCalculator();
    private final JLabel price = new JLabel();
    private final JLabel breakdown = Theme.muted("");

    public PriceCard(DesignController controller, Runnable addToCart) {
        super(new BorderLayout(0, 10));
        setBackground(Theme.LIGHT_BG);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(14, 16, 16, 16)));
        price.setFont(Theme.PRICE);
        price.setForeground(Theme.TEXT);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(Theme.muted("Price per shirt"), BorderLayout.NORTH);
        top.add(price, BorderLayout.CENTER);
        top.add(breakdown, BorderLayout.SOUTH);

        FlatButton add = new FlatButton("Add to cart", Icons.of(Icons.Kind.CART, 16, Color.WHITE), FlatButton.Style.ACCENT);
        add.addActionListener(e -> addToCart.run());

        add(top, BorderLayout.CENTER);
        add(add, BorderLayout.SOUTH);

        controller.getModel().addListener(this::show);
        show(controller.getModel().getShirt());
    }

    private void show(Shirt shirt) {
        price.setText(PriceCalculator.format(calculator.calculate(shirt)));
        breakdown.setText(String.format(Locale.ROOT, "%s ×%.1f  ·  size %s ×%.1f  ·  %d layer(s)",
                shirt.getFabric().getName(), shirt.getFabric().getPriceMultiplier(),
                shirt.getSize(), calculator.getSizeFactor(shirt.getSize()), shirt.getStickers().size()));
    }
}
