package com.clothcraft.ui;

import com.clothcraft.command.Command;
import com.clothcraft.command.CommandHistory;
import com.clothcraft.exception.InvalidDesignException;
import com.clothcraft.model.DesignModel;
import com.clothcraft.model.Shirt;

import javax.swing.JOptionPane;
import java.awt.Component;

/**
 * The "controller" of MVC: the views send every change through here. It runs the
 * command via the {@link CommandHistory} and shows an error message if the change
 * is rejected (the previous design is then kept).
 */
public class DesignController {

    private final DesignModel model;
    private final CommandHistory history;
    private final Component parent;

    public DesignController(DesignModel model, CommandHistory history, Component parent) {
        this.model = model;
        this.history = history;
        this.parent = parent;
    }

    public DesignModel getModel() {
        return model;
    }

    public CommandHistory getHistory() {
        return history;
    }

    /** Executes the command; returns false (after showing an error) if it was rejected. */
    public boolean execute(Command command) {
        try {
            history.execute(command);
            return true;
        } catch (InvalidDesignException e) {
            showError("Invalid design", e.getMessage());
            return false;
        }
    }

    public void undo() {
        history.undo();
    }

    public void redo() {
        try {
            history.redo();
        } catch (InvalidDesignException e) {
            showError("Cannot redo", e.getMessage());
        }
    }

    /** Replaces the whole design (File / New, File / Open) and clears the undo history. */
    public void replaceDesign(Shirt shirt) {
        model.setShirt(shirt);
        history.clear();
    }

    public void showError(String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.ERROR_MESSAGE);
    }
}
