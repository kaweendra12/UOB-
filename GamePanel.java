package spiritpond.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.awt.Dimension;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;

import spiritpond.api.Puzzle;
import spiritpond.api.Soul;
import spiritpond.logic.GameEngine;
import spiritpond.logic.GameEngine.Result;

/** Screen 3: the sacred pond. The player counts the fish (souls) in the picture from the API. */
public class GamePanel extends SceneBackground {
    private final AppWindow app;

    private final JLabel guardianLabel = Theme.label(" ", Theme.BOLD, Theme.TEXT);
    private final JLabel scoreLabel = Theme.label(" ", Theme.HEADING, Theme.GOLD);
    private final JLabel lanternLabel = Theme.label(" ", Theme.HEADING, Theme.GOLD);
    private final JLabel gatheringLabel = Theme.label(" ", Theme.HEADING, Theme.GOLD);
    private final JLabel imageLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel statusLabel = Theme.label(" ", Theme.BOLD, Theme.OK);
    private final JTextField answerField = Theme.field(new JTextField(5));
    private final JButton submitButton = Theme.goldButton("Guide Them Home");
    private final JButton nextButton = Theme.ghostButton("Next Gathering");
    private final JButton leaveButton = Theme.ghostButton("Leave Temple");
    private final JProgressBar progress = new JProgressBar(0, GameEngine.TOTAL_GATHERINGS);
    private final JLabel soulLabel = Theme.label(" ", Theme.BODY, Theme.GOLD);
    private int soulTicket;
    
    
    public GamePanel(AppWindow app) {
        this.app = app;
        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG);
        setBorder(BorderFactory.createEmptyBorder(20, 36, 20, 36));

        // top: guardian name, score, lanterns (lives)
        guardianLabel.setHorizontalAlignment(SwingConstants.LEFT);
        scoreLabel.setHorizontalAlignment(SwingConstants.CENTER);
        lanternLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        JPanel hud = new JPanel(new GridLayout(1, 3));
        hud.setOpaque(false);
        hud.add(guardianLabel);
        hud.add(scoreLabel);
        hud.add(lanternLabel);
        add(hud, BorderLayout.NORTH);

        // middle: gathering title and the fish picture
        gatheringLabel.setHorizontalAlignment(SwingConstants.LEFT);
        imageLabel.setOpaque(true);
        imageLabel.setBackground(new Color(0xE8E8E8)); // the API pictures have a light grey background
        imageLabel.setForeground(Color.DARK_GRAY);
        imageLabel.setFont(Theme.BODY);
        imageLabel.setBorder(BorderFactory.createLineBorder(Theme.GOLD, 4, true));
        JPanel middle = new JPanel(new BorderLayout(0, 10));
        middle.setOpaque(false);
        middle.add(gatheringLabel, BorderLayout.NORTH);
        middle.add(imageLabel, BorderLayout.CENTER);
     // the guardian watches over the counting, scaled down so he fits beside the picture
        JLabel guardianPicture = new JLabel(new ImageIcon(SpriteLoader.load("guardian2.png", 430)));
        guardianPicture.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        middle.add(guardianPicture, BorderLayout.EAST);
        add(middle, BorderLayout.CENTER);

        // bottom: answer controls, status line, progress and leave button
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 4));
        controls.setOpaque(false);
        controls.add(Theme.label("How many fish do you see?", Theme.BOLD, Theme.TEXT));
        controls.add(answerField);
        controls.add(submitButton);
        controls.add(nextButton);

        progress.setStringPainted(true);
        progress.setForeground(Theme.GOLD);
        progress.setBackground(Theme.PANEL);
        progress.setBorder(BorderFactory.createLineBorder(Theme.GOLD));
        JPanel bottomRow = new JPanel(new BorderLayout(12, 0));
        bottomRow.setOpaque(false);
        bottomRow.add(progress, BorderLayout.CENTER);
        bottomRow.add(leaveButton, BorderLayout.EAST);
        soulLabel.setPreferredSize(new Dimension(880, 24));
        soulLabel.setMaximumSize(new Dimension(880, 24));
        soulLabel.setHorizontalAlignment(SwingConstants.CENTER);

        JPanel south = new JPanel();
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.setOpaque(false);
        south.add(controls);
        south.add(statusLabel);
        south.add(soulLabel);
        south.add(Box.createVerticalStrut(8));
        south.add(bottomRow);
        add(south, BorderLayout.SOUTH);

        // EVENTS: button clicks and the Enter key
        submitButton.addActionListener(e -> submitAnswer());
        answerField.addActionListener(e -> submitAnswer());
        nextButton.addActionListener(e -> loadPuzzle());
        leaveButton.addActionListener(e -> {
            app.getUsers().recordScore(app.getCurrentUser(), app.getEngine().getScore());
            app.showLogin();
        });
    }

    /** Called by AppWindow when a player logs in or plays again. */
    public void startNewGame() {
        app.getEngine().reset();
        guardianLabel.setText("Guardian " + app.getCurrentUser());
        updateHud();
        loadPuzzle();
    }

    /** Gets a new picture from the API in the background, so the window never freezes. */
    private void loadPuzzle() {
    	soulTicket++;
    	soulLabel.setText(" ");
        submitButton.setEnabled(false);
        answerField.setEnabled(false);
        nextButton.setVisible(false);
        statusLabel.setForeground(Theme.MUTED);
        statusLabel.setText("The souls are gathering...");
        imageLabel.setIcon(null);
        imageLabel.setText("Loading the pond...");

        new SwingWorker<Round, Void>() {
            @Override
            protected Round doInBackground() throws Exception {
                Puzzle puzzle = app.getClient().fetchPuzzle();
                BufferedImage image = app.getClient().fetchImage(puzzle.getImageUrl());
                return new Round(puzzle.getFish(), image);
            }

            @Override
            protected void done() {
                try {
                    Round round = get();
                    app.getEngine().setFishCount(round.fish);
                    imageLabel.setText(null);
                    imageLabel.setIcon(new ImageIcon(fit(round.image)));
                    statusLabel.setText(" ");
                    answerField.setText("");
                    answerField.setEnabled(true);
                    submitButton.setEnabled(true);
                    answerField.requestFocusInWindow();
                } catch (Exception ex) {
                    imageLabel.setText("The pond could not be reached. Check your internet connection.");
                    statusLabel.setForeground(Theme.ERROR);
                    statusLabel.setText("Could not load a new gathering.");
                    nextButton.setText("Try Again");
                    nextButton.setVisible(true);
                }
            }
        }.execute();
    }

    private void submitAnswer() {
        int guess;
        try {
            guess = Integer.parseInt(answerField.getText().trim());
        } catch (NumberFormatException ex) {
            statusLabel.setForeground(Theme.ERROR);
            statusLabel.setText("Please enter a whole number.");
            return;
        }

        GameEngine engine = app.getEngine();
        Result result = engine.checkAnswer(guess);
        if (!engine.isGameOver()) {
            app.getSfx().play(result == Result.CORRECT ? "correct" : "wrong");
        }
        updateHud();

        if (result == Result.CORRECT) {
            statusLabel.setForeground(Theme.OK);
            statusLabel.setText("The souls rise into the light! +" + engine.getLastPoints());
            if (engine.isWon()) {
                finishGame();
            } else {
                submitButton.setEnabled(false);
                answerField.setEnabled(false);
                nextButton.setText("Next Gathering");
                nextButton.setVisible(true);
                releaseSoul();
            }
        } else if (engine.isLost()) {
            finishGame();
        } else {
            statusLabel.setForeground(Theme.ERROR);
            statusLabel.setText("Not correct. A lantern flickers out. Try again.");
            answerField.selectAll();
            answerField.requestFocusInWindow();
        }
    }

    private void finishGame() {
    	app.getSfx().play(app.getEngine().isWon() ? "victory" : "lose");
        app.getUsers().recordScore(app.getCurrentUser(), app.getEngine().getScore());
        app.showResult();
    }

    private void updateHud() {
        GameEngine engine = app.getEngine();
        scoreLabel.setText("Spirit Energy: " + engine.getScore());

        StringBuilder lanterns = new StringBuilder("Lanterns: ");
        for (int i = 0; i < GameEngine.MAX_LIVES; i++) {
            lanterns.append(i < engine.getLives() ? "\u25CF " : "\u25CB ");
        }
        lanternLabel.setText(lanterns.toString());

        int gathering = Math.min(engine.getRescued() + 1, GameEngine.TOTAL_GATHERINGS);
        gatheringLabel.setText("Gathering " + gathering + " of " + GameEngine.TOTAL_GATHERINGS);
        progress.setValue(engine.getRescued());
        progress.setString("Souls guided: " + engine.getRescued() + " / " + GameEngine.TOTAL_GATHERINGS);
    }
    
    /** A correct count releases a soul. The name comes from a second web service. */
    private void releaseSoul() {
        final int ticket = ++soulTicket;
        new SwingWorker<Soul, Void>() {
            @Override
            protected Soul doInBackground() throws Exception {
                return app.getSouls().fetchSoul();
            }

            @Override
            protected void done() {
                if (ticket != soulTicket) {
                    return;   // the player has already moved on
                }
                try {
                    Soul soul = get();
                    soulLabel.setText("The soul of " + soul.getName() + " from " + soul.getCountry() + " is released.");
                } catch (Exception e) {
                    soulLabel.setText("A soul is released into the light.");   // the story works offline too
                }
            }
        }.execute();
    }

    /** Shrinks big pictures so they fit the pond frame. */
    private Image fit(BufferedImage image) {
        double scale = Math.min(1.0, Math.min(640.0 / image.getWidth(), 280.0 / image.getHeight()));
        if (scale >= 1.0) {
            return image;
        }
        return image.getScaledInstance((int) (image.getWidth() * scale),
                (int) (image.getHeight() * scale), Image.SCALE_SMOOTH);
    }

    /** One finished download: the fish count and the picture. */
    private static class Round {
        final int fish;
        final BufferedImage image;

        Round(int fish, BufferedImage image) {
            this.fish = fish;
            this.image = image;
        }
    }
}