package spiritpond.ui;

import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import spiritpond.logic.GameEngine;

/** Screen 4: game over, with the player's score and the leaderboard. */
public class ResultPanel extends SceneBackground {
    private final AppWindow app;
    private final JLabel titleLabel = Theme.label(" ", Theme.TITLE, Theme.GOLD);
    private final JLabel messageLabel = Theme.label(" ", Theme.BODY, Theme.MUTED);
    private final JLabel scoreLabel = Theme.label(" ", new Font(Font.SERIF, Font.BOLD, 56), Theme.GOLD);
    private final JLabel bestLabel = Theme.label(" ", Theme.BODY, Theme.TEXT);
    private final JTextArea board = new JTextArea(6, 22);

    public ResultPanel(AppWindow app) {
        this.app = app;
        setBackground(Theme.BG);
        setLayout(new GridBagLayout());

        JPanel resultCard = Theme.card();
        resultCard.add(titleLabel);
        resultCard.add(Box.createVerticalStrut(8));
        resultCard.add(messageLabel);
        resultCard.add(Box.createVerticalStrut(8));
        resultCard.add(scoreLabel);
        resultCard.add(bestLabel);
        resultCard.add(Box.createVerticalStrut(16));
        JButton againButton = Theme.goldButton("Guide Again");
        JButton leaveButton = Theme.ghostButton("Leave Temple");
        resultCard.add(againButton);
        resultCard.add(Box.createVerticalStrut(8));
        resultCard.add(leaveButton);

        board.setEditable(false);
        board.setFont(Theme.BODY);
        board.setBackground(Theme.PANEL);
        board.setForeground(Theme.TEXT);
        board.setAlignmentX(JPanel.CENTER_ALIGNMENT);
        JPanel boardCard = Theme.card();
        boardCard.add(Theme.label("Hall of Guardians", Theme.HEADING, Theme.GOLD));
        boardCard.add(Box.createVerticalStrut(12));
        boardCard.add(board);

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 14, 0, 14);
        add(resultCard, c);
        add(boardCard, c);

        // EVENTS
        againButton.addActionListener(e -> app.startCounting());
        leaveButton.addActionListener(e -> app.showLogin());
    }

    /** Fills the screen with the latest result and the leaderboard. */
    public void refresh() {
        GameEngine engine = app.getEngine();
        titleLabel.setText(engine.isWon() ? "The Pond Is at Peace" : "The Lanterns Have Gone Out");
        messageLabel.setText(engine.isWon()
                ? "All " + GameEngine.TOTAL_GATHERINGS + " gatherings were guided to the light"
                : "Some souls are still lost. Try again!");
        scoreLabel.setText(String.valueOf(engine.getScore()));
        bestLabel.setText("Your best Spirit Energy: " + app.getUsers().getBestScore(app.getCurrentUser()));

        StringBuilder text = new StringBuilder();
        for (String line : app.getUsers().getTopScores(5)) {
            text.append(line).append("\n");
        }
        board.setText(text.toString());
    }
}