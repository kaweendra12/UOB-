package spiritpond.ui;

import java.awt.GridBagLayout;
import java.awt.event.ActionListener;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.JCheckBox;
import javax.swing.JComponent;


/** Screen 1: the temple gate (login). */
public class LoginPanel extends SceneBackground {
    private final JTextField nameField = Theme.field(new JTextField(18));
    private final JPasswordField passwordField = Theme.field(new JPasswordField(18));
    private final JLabel errorLabel = Theme.label(" ", Theme.BODY, Theme.ERROR);
    private final JCheckBox rememberBox = new JCheckBox("Keep me signed in"); 
    
    public LoginPanel(AppWindow app) {
        setBackground(Theme.BG);
        setLayout(new GridBagLayout());

        JPanel card = Theme.card();
        card.add(Theme.label("Guardian of the Sacred Pond", Theme.TITLE, Theme.GOLD));
        card.add(Theme.label("The lost souls are waiting. Open the temple gate.", Theme.BODY, Theme.MUTED));
        card.add(Box.createVerticalStrut(18));
        card.add(Theme.label("Guardian name", Theme.BOLD, Theme.TEXT));
        card.add(nameField);
        card.add(Box.createVerticalStrut(10));
        card.add(Theme.label("Secret word", Theme.BOLD, Theme.TEXT));
        card.add(passwordField);
        card.add(Box.createVerticalStrut(8));
        card.add(rememberBox);
        card.add(Box.createVerticalStrut(16));

        JButton openButton = Theme.goldButton("Open the Gate");
        card.add(openButton);
        card.add(Box.createVerticalStrut(8));
        card.add(errorLabel);
        card.add(Box.createVerticalStrut(8));
        JButton createButton = Theme.ghostButton("Become a guardian");
        card.add(createButton);
        add(card);
        
        rememberBox.setOpaque(false);
        rememberBox.setForeground(Theme.TEXT);
        rememberBox.setFont(Theme.BODY);
        rememberBox.setFocusPainted(false);
        rememberBox.setAlignmentX(JComponent.CENTER_ALIGNMENT);

        // EVENT: clicking the button, or pressing Enter in the password field
        ActionListener login = e -> {
            String name = nameField.getText().trim();
            String password = new String(passwordField.getPassword());
            if (app.getUsers().login(name, password)) {
                app.getSfx().play("select");
                app.signIn(name, rememberBox.isSelected());
            } else {
                errorLabel.setText("The gate stays closed: wrong name or secret word");
                app.getSfx().play("error");
            }
        };
        openButton.addActionListener(login);
        passwordField.addActionListener(login);

        // EVENT: clicking "Become a guardian" switches to the register screen
        createButton.addActionListener(e -> app.showRegister());
    }

    /** Empties the fields when the screen is shown again. */
    public void clear() {
        nameField.setText("");
        passwordField.setText("");
        errorLabel.setText(" ");
        rememberBox.setSelected(false);
    }
}