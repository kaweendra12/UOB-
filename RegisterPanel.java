package spiritpond.ui;

import java.awt.GridBagLayout;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** Screen 2: the guardian oath (registration). */
public class RegisterPanel extends SceneBackground {
    private final JTextField nameField = Theme.field(new JTextField(18));
    private final JPasswordField passwordField = Theme.field(new JPasswordField(18));
    private final JPasswordField repeatField = Theme.field(new JPasswordField(18));
    private final JLabel errorLabel = Theme.label(" ", Theme.BODY, Theme.ERROR);

    public RegisterPanel(AppWindow app) {
        setBackground(Theme.BG);
        setLayout(new GridBagLayout());

        JPanel card = Theme.card();
        card.add(Theme.label("Take the Guardian Oath", Theme.TITLE, Theme.GOLD));
        card.add(Box.createVerticalStrut(16));
        card.add(Theme.label("Guardian name", Theme.BOLD, Theme.TEXT));
        card.add(nameField);
        card.add(Box.createVerticalStrut(8));
        card.add(Theme.label("Secret word", Theme.BOLD, Theme.TEXT));
        card.add(passwordField);
        card.add(Box.createVerticalStrut(8));
        card.add(Theme.label("Repeat secret word", Theme.BOLD, Theme.TEXT));
        card.add(repeatField);
        card.add(Box.createVerticalStrut(14));

        JButton joinButton = Theme.goldButton("Join the Temple");
        card.add(joinButton);
        card.add(Box.createVerticalStrut(8));
        card.add(errorLabel);
        card.add(Box.createVerticalStrut(8));
        JButton backButton = Theme.ghostButton("Back to the gate");
        card.add(backButton);
        add(card);

        // EVENT: clicking "Join the Temple"
        joinButton.addActionListener(e -> {
            String password = new String(passwordField.getPassword());
            if (!password.equals(new String(repeatField.getPassword()))) {
                errorLabel.setText("The secret words do not match");
                app.getSfx().play("error");
                return;
            }
            String problem = app.getUsers().register(nameField.getText(), password);
            if (problem == null) {
            	app.getSfx().play("select");
            	app.signIn(nameField.getText().trim(), false); // registered means logged in
            } else {
                errorLabel.setText(problem);
                app.getSfx().play("error");
            }
        });

        // EVENT: clicking "Back to the gate"
        backButton.addActionListener(e -> app.logout());
    }

    /** Empties the fields when the screen is shown again. */
    public void clear() {
        nameField.setText("");
        passwordField.setText("");
        repeatField.setText("");
        errorLabel.setText(" ");
    }
}