package com.clothcraft.ui;

import com.clothcraft.command.ChangeSizeCommand;
import com.clothcraft.exception.InvalidMeasurementException;
import com.clothcraft.model.Size;
import com.clothcraft.service.SizeRecommender;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

/**
 * Asks for height, weight and shoulder width and suggests a size with the
 * rule-based {@link SizeRecommender}. "Apply" changes the size of the design
 * (as an undoable command).
 */
public class SizeRecommenderDialog extends JDialog {

    private final SizeRecommender recommender = new SizeRecommender();
    private final JTextField heightField = new JTextField(6);
    private final JTextField weightField = new JTextField(6);
    private final JTextField shoulderField = new JTextField(6);
    private final JLabel result = new JLabel(" ");
    private final JButton applyButton = new JButton("Apply size");
    private Size suggestion;

    public SizeRecommenderDialog(JFrame owner, DesignController controller) {
        super(owner, "Size recommendation", true);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel(String.format("Height (cm, %.0f-%.0f):", SizeRecommender.MIN_HEIGHT, SizeRecommender.MAX_HEIGHT)));
        form.add(heightField);
        form.add(new JLabel(String.format("Weight (kg, %.0f-%.0f):", SizeRecommender.MIN_WEIGHT, SizeRecommender.MAX_WEIGHT)));
        form.add(weightField);
        form.add(new JLabel(String.format("Shoulder width (cm, %.0f-%.0f):", SizeRecommender.MIN_SHOULDER, SizeRecommender.MAX_SHOULDER)));
        form.add(shoulderField);

        result.setFont(result.getFont().deriveFont(Font.BOLD, 16f));
        JLabel note = new JLabel("<html><small>A simple rule-based formula, not AI. "
                + "The shoulder width counts the most.</small></html>");

        JButton recommend = new JButton("Recommend");
        recommend.addActionListener(e -> recommend());
        getRootPane().setDefaultButton(recommend);
        applyButton.setEnabled(false);
        applyButton.addActionListener(e -> {
            controller.execute(new ChangeSizeCommand(controller.getModel(), suggestion));
            dispose();
        });
        JButton close = new JButton("Close");
        close.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(recommend);
        buttons.add(applyButton);
        buttons.add(close);

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(note, BorderLayout.NORTH);
        center.add(result, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));
        content.add(form, BorderLayout.NORTH);
        content.add(center, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
        pack();
        setLocationRelativeTo(owner);
    }

    private void recommend() {
        try {
            suggestion = recommender.recommend(heightField.getText(), weightField.getText(), shoulderField.getText());
            result.setText("Suggested size: " + suggestion);
            applyButton.setEnabled(true);
        } catch (InvalidMeasurementException e) {
            suggestion = null;
            result.setText(" ");
            applyButton.setEnabled(false);
            JOptionPane.showMessageDialog(this, e.getMessage(), "Invalid measurement", JOptionPane.ERROR_MESSAGE);
        }
    }
}
