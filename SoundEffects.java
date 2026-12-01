package spiritpond.audio;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;

/**
 * Short sound effects (clicks, sword swings, hits, chimes). The screens only call play("name").
 * Files live in audio/sfx/ as WAV. If a file is missing, that sound is simply skipped.
 */
public class SoundEffects {
    private static final String[] NAMES = {
        "move", "select", "intro", "error", "swing", "hit", "ougir_down",
        "pond_hit", "wave_clear", "victory", "lose", "correct", "wrong" };

    private final Map<String, Clip> clips = new HashMap<>();
    private boolean muted;
    private boolean warned;

    public SoundEffects() {
        for (String name : NAMES) {
            Clip clip = load(name + ".wav");
            if (clip != null) {
                clips.put(name, clip);
            }
        }
    }

    /** Plays a sound from the start. A quick repeat restarts it. */
    public void play(String name) {
        Clip clip = clips.get(name);
        if (muted || clip == null) {
            return;
        }
        if (clip.isRunning()) {
            clip.stop();
        }
        clip.setFramePosition(0);
        clip.start();
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    private Clip load(String fileName) {
        try {
            AudioInputStream stream = AudioSystem.getAudioInputStream(new File("audio/sfx/" + fileName));
            Clip clip = AudioSystem.getClip();
            clip.open(stream);
            return clip;
        } catch (Exception e) {
            if (!warned) {
                warned = true;
                System.err.println("Sound effect not loaded: " + fileName + " (" + e.getMessage()
                        + "). The game continues without some sound effects.");
            }
            return null;
        }
    }
}