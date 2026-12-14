package com.clothcraft.ui;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;
import com.clothcraft.service.PriceCalculator;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/** Optional feature (UC11): two saved designs side by side with their properties and prices. */
public class CompareDialog extends JDialog {

    public CompareDialog(JFrame owner, Shirt left, String leftName, Shirt right, String rightName) {
        super(owner, "Compare designs", true);
        PriceCalculator calculator = new PriceCalculator();

        JPanel columns = new JPanel(new GridLayout(1, 2, 12, 0));
        columns.add(column(left, leftName, calculator));
        columns.add(column(right, rightName, calculator));

        double difference = calculator.calculate(right) - calculator.calculate(left);
        JLabel diff = new JLabel(String.format("Price difference (right - left): %s%s",
                difference >= 0 ? "+" : "-", PriceCalculator.format(Math.abs(difference))));

        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());
        JPanel south = new JPanel(new BorderLayout());
        south.add(diff, BorderLayout.WEST);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(close);
        south.add(buttons, BorderLayout.EAST);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 6, 10));
        content.add(columns, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(760, 600);
        setLocationRelativeTo(owner);
    }

    private static JPanel column(Shirt shirt, String name, PriceCalculator calculator) {
        ShirtCanvas canvas = new ShirtCanvas(new DesignModel(shirt));
        canvas.setPreferredSize(new Dimension(300, 340));

        JPanel props = new JPanel(new GridLayout(0, 2, 4, 2));
        addProp(props, "Collar", shirt.getCollar().toString());
        addProp(props, "Sleeves", shirt.getSleeves().toString());
        addProp(props, "Fabric", shirt.getFabric().getName());
        addProp(props, "Color", shirt.getColorHex());
        addProp(props, "Pocket", shirt.getPocket().toString());
        addProp(props, "Size", shirt.getSize().toString());
        addProp(props, "Stickers", String.valueOf(shirt.getStickers().size()));
        addProp(props, "Price", PriceCalculator.format(calculator.calculate(shirt)));

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBorder(BorderFactory.createTitledBorder(name));
        panel.add(canvas, BorderLayout.CENTER);
        panel.add(props, BorderLayout.SOUTH);
        return panel;
    }

    private static void addProp(JPanel panel, String label, String value) {
        panel.add(new JLabel(label + ":"));
        panel.add(new JLabel(value));
    }
}
