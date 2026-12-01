package spiritpond;

import javax.swing.SwingUtilities;

import spiritpond.ui.AppWindow;

public class Main {
    public static void main(String[] args) {
        // Swing windows must be created on the event dispatch thread
        SwingUtilities.invokeLater(() -> new AppWindow().setVisible(true));
    }
}