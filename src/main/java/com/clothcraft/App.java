package com.clothcraft;

import com.clothcraft.exception.SaveLoadException;
import com.clothcraft.order.OrderHistory;
import com.clothcraft.persistence.SerializationService;
import com.clothcraft.ui.MainFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.io.File;

/**
 * Entry point: loads the order history and opens the main window. If the path of a
 * design (.ccd) is given as the first argument – which is what Windows does when a
 * .ccd file is double-clicked after running register-ccd.bat – that design is opened.
 */
public class App {

    /** The order history is kept in the user's home folder. */
    public static final File HISTORY_FILE =
            new File(System.getProperty("user.home"), ".clothcraft" + File.separator + "order-history.ser");

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            com.clothcraft.ui.Fonts.register(); // Urdu / Arabic calligraphy and display fonts
            com.clothcraft.ui.Theme.install();
            OrderHistory history;
            try {
                history = new SerializationService().loadHistory(HISTORY_FILE);
            } catch (SaveLoadException e) {
                JOptionPane.showMessageDialog(null, e.getMessage() + "\nStarting with an empty order history.",
                        "ClothCraft", JOptionPane.WARNING_MESSAGE);
                history = new OrderHistory();
            }
            MainFrame frame = new MainFrame(history, HISTORY_FILE);
            frame.setVisible(true);
            // a design file given on the command line (double-click on a .ccd file) is opened right away
            if (args.length > 0 && !args[0].isBlank()) {
                frame.openDesignFile(new File(args[0]));
            }
        });
    }
}
