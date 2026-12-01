package spiritpond.audio;

import java.io.File;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;

/**
 * Plays the three music loops and switches between them.
 * Game music plays everywhere except the fight. The fight pauses it and starts the fight
 * track plus a quiet wave track (same tempo, so they blend). When the fight ends, the game
 * music continues from where it paused. If a file is missing, the game still runs, silently.
 */
public class MusicManager {
    private static final float GAME_DB = -8f;
    private static final float FIGHT_DB = -0f;
    private static final float WAVE_BASE_DB = -2f;   // wave track is quiet...
    private static final float WAVE_STEP_DB = -0f;     // ...and a little louder each wave

    private final Clip game = load("game_bgm.wav");
    private final Clip wave = load("wave_bgm.wav");
    private final Clip fight = load("fight_bgm.wav");

    private boolean fighting;
    private boolean muted;
    private int gameResumeFrame;

    public MusicManager() {
        setGain(game, GAME_DB);
        setGain(fight, FIGHT_DB);
        setGain(wave, WAVE_BASE_DB);
    }

    /** Starts (or resumes) the game music. Does nothing during a fight or if it is already playing. */
    public void playGame() {
        if (fighting || game == null || game.isRunning()) {
            return;
        }
        game.setFramePosition(Math.min(gameResumeFrame, game.getFrameLength() - 1));
        game.loop(Clip.LOOP_CONTINUOUSLY);
    }

    /** The fight starts: pause the game music, start the fight track and the quiet wave track together. */
    public void enterFight() {
        if (fighting) {
            return;
        }
        fighting = true;
        if (game != null && game.isRunning()) {
            gameResumeFrame = game.getFramePosition() % Math.max(1, game.getFrameLength());
            game.stop();
        }
        startFromBeginning(fight);
        startFromBeginning(wave);
    }

    /** The fight is over: stop both fight tracks and let the game music continue. */
    public void leaveFight() {
        if (!fighting) {
            return;
        }
        fighting = false;
        if (fight != null) {
            fight.stop();
        }
        if (wave != null) {
            wave.stop();
        }
        playGame();
    }

    /** Wave 1, 2 or 3: the wave track gets a little louder each time. */
    public void setWave(int waveNumber) {
        setGain(wave, WAVE_BASE_DB + WAVE_STEP_DB * (Math.max(1, waveNumber) - 1));
    }

    /** Turns all music off or on. Returns true if it is now muted. */
    public boolean toggleMute() {
        muted = !muted;
        applyMute(game);
        applyMute(wave);
        applyMute(fight);
        return muted;
    }

    private void startFromBeginning(Clip clip) {
        if (clip != null) {
            clip.setFramePosition(0);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    private void setGain(Clip clip, float decibels) {
        if (clip != null && clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl control = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), decibels)));
        }
    }

    private void applyMute(Clip clip) {
        if (clip != null && clip.isControlSupported(BooleanControl.Type.MUTE)) {
            ((BooleanControl) clip.getControl(BooleanControl.Type.MUTE)).setValue(muted);
        }
    }

    private static Clip load(String fileName) {
        try {
            AudioInputStream stream = AudioSystem.getAudioInputStream(new File("audio/" + fileName));
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            return clip;
        } catch (Exception e) {
            System.err.println("Music file not loaded: " + fileName + " (" + e.getMessage() + ")");
            return null;
        }
    }
}