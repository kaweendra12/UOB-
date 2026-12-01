package spiritpond.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Random;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;

import spiritpond.logic.BattleEngine;
import spiritpond.logic.BattleEngine.AttackResult;
import spiritpond.logic.BattleEngine.OugirType;

/**
 * The Ougir battle screen. This class only draws, runs the clock and handles input.
 * All the rules (lanes, waves, types, pond health) live in BattleEngine.
 * Events here: key presses (arrows, Space, Esc) and a Swing Timer tick every 100 ms.
 */
public class BattlePanel extends JPanel {
    private enum Phase { PLAYING, WAVE_CLEARED, WON, LOST }

    private static final int TICK_MS = 100;
    private static final int[] LIFETIME_MS = { 5000, 4200, 3600 };  // time before an Ougir reaches the pond
    private static final int[] SPAWN_TICKS = { 16, 12, 9 };         // ticks between new Ougirs, per wave
    private static final String[] WAVE_TEXT = {
        "Wave 1: the Ougirs rise!",
        "Wave 2: fast Ougirs are coming!",
        "Wave 3: tough Ougirs, hit them twice!" };
    private static final int HIT_COOLDOWN = 3;     // 0.3 s to recharge after an attack
    private static final int MISS_COOLDOWN = 7;    // 0.7 s after swinging at an empty lane
    private static final int SPRITE = 140;         // size the Ougir sprites are loaded at
    private static final int GUARDIAN_SIZE = 140;
    private static final int DEFEAT_FRAMES = 6;
    private static final int AREA_TOP = 70;
    private static final int AREA_BOTTOM_MARGIN = 120;

    private final AppWindow app;
    private final BattleEngine engine;
    private final Random random = new Random();
    private final Timer timer;

    private final Image[] walk = new Image[4];
    private final Image[] attackFrames = new Image[4];
    private final Image[] defeat = new Image[DEFEAT_FRAMES];
    private final Image guardianImage;

    // per lane
    private final int[] age = new int[BattleEngine.LANES];          // ms walking, -1 = no Ougir
    private final int[] lifetime = new int[BattleEngine.LANES];     // ms this Ougir gets
    private final int[] defeatTick = new int[BattleEngine.LANES];   // defeat animation, -1 = none
    private final int[] defeatY = new int[BattleEngine.LANES];
    private final int[] defeatSize = new int[BattleEngine.LANES];
    private final int[] hitFlash = new int[BattleEngine.LANES];

    private Phase phase = Phase.PLAYING;
    private int phaseTicks;
    private int spawnCounter;
    private int frameTick;
    private int cooldown;
    private boolean wasGuardian;   // was this player already a guardian when the battle started?

    public BattlePanel(AppWindow app) {
        this.app = app;
        this.engine = app.getBattleEngine();
        setBackground(Theme.BG);
        Arrays.fill(age, -1);
        Arrays.fill(defeatTick, -1);

        for (int i = 0; i < walk.length; i++) {
            walk[i] = SpriteLoader.load("ougir_states/ougir_walk_" + (i + 1) + ".png", SPRITE);
            attackFrames[i] = SpriteLoader.load("ougir_states/ougir_attack_" + (i + 1) + ".png", SPRITE);
        }
        for (int i = 0; i < defeat.length; i++) {
            defeat[i] = SpriteLoader.load("ougir_states/ougir_defeat_" + (i + 1) + ".png", SPRITE);
        }
        guardianImage = SpriteLoader.load("guardian.png", GUARDIAN_SIZE);

        // EVENT: the timer ticks every 100 ms and moves the game forward
        timer = new Timer(TICK_MS, e -> tick());

        // EVENTS: key presses
        bindKey(KeyEvent.VK_LEFT, "left", () -> {
            if (phase == Phase.PLAYING) {
                engine.moveLeft();
                repaint();
            }
        });
        bindKey(KeyEvent.VK_RIGHT, "right", () -> {
            if (phase == Phase.PLAYING) {
                engine.moveRight();
                repaint();
            }
        });
        bindKey(KeyEvent.VK_SPACE, "attack", this::attack);
        bindKey(KeyEvent.VK_ESCAPE, "leave", app::showLogin);
    }

    /** Connects one key to one action, but only while the battle is running. */
    private void bindKey(int keyCode, String name, Runnable action) {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyCode, 0), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (timer.isRunning()) {
                    action.run();
                }
            }
        });
    }

    /** Starts a fresh battle (called by AppWindow). */
    public void startBattle() {
        engine.reset();
        wasGuardian = app.getUsers().isGuardian(app.getCurrentUser());
        Arrays.fill(age, -1);
        Arrays.fill(defeatTick, -1);
        Arrays.fill(hitFlash, 0);
        phase = Phase.PLAYING;
        phaseTicks = 0;
        spawnCounter = 0;
        frameTick = 0;
        cooldown = 0;
        engine.startNextWave();
        app.getMusic().setWave(engine.getWave());
        timer.start();
        repaint();
    }

    /** Stops the clock when the player leaves this screen. */
    public void stop() {
        timer.stop();
    }

    private int waveIndex() {
        return Math.max(0, Math.min(engine.getWave(), BattleEngine.TOTAL_WAVES) - 1);
    }

    private int sizeOf(OugirType type) {
        switch (type) {
            case TOUGH: return 140;
            case FAST: return 92;
            default: return 110;
        }
    }

    /** The guardian attacks the Ougir in his lane. */
    private void attack() {
        if (phase != Phase.PLAYING || cooldown > 0) {
            return;
        }
        int lane = engine.getGuardianLane();
        OugirType type = engine.getType(lane);
        int ageBefore = age[lane];
        AttackResult result = engine.attack();
        app.getSfx().play(result == AttackResult.MISS ? "swing"
                : result == AttackResult.HIT ? "hit" : "ougir_down");
        if (result == AttackResult.MISS) {
            cooldown = MISS_COOLDOWN;           // swinging at nothing costs more time
        } else if (result == AttackResult.HIT) {
            cooldown = HIT_COOLDOWN;
            hitFlash[lane] = 3;
        } else {
            cooldown = HIT_COOLDOWN;
            int size = sizeOf(type);
            defeatTick[lane] = 0;               // start the defeat animation
            defeatSize[lane] = size;
            defeatY[lane] = ougirY(ageBefore, lifetime[lane], size);
            age[lane] = -1;
        }
        repaint();
    }

    /** One timer tick: animate, spawn, move Ougirs, check win and lose. */
    private void tick() {
        frameTick++;
        if (cooldown > 0) {
            cooldown--;
        }
        for (int lane = 0; lane < BattleEngine.LANES; lane++) {
            if (hitFlash[lane] > 0) {
                hitFlash[lane]--;
            }
            if (defeatTick[lane] >= 0) {
                defeatTick[lane]++;
                if (defeatTick[lane] >= DEFEAT_FRAMES * 2) {
                    defeatTick[lane] = -1;
                }
            }
        }

        if (phase == Phase.PLAYING) {
            spawnCounter++;
            if (spawnCounter >= SPAWN_TICKS[waveIndex()]) {
                spawnCounter = 0;
                int lane = random.nextInt(BattleEngine.LANES);
                if (engine.spawnOugir(lane)) {
                    age[lane] = 0;
                    lifetime[lane] = (int) (LIFETIME_MS[waveIndex()] * engine.getType(lane).getLifeFactor());
                } else {
                    spawnCounter = SPAWN_TICKS[waveIndex()] - 1;   // lane was busy: try again next tick
                }
            }
            for (int lane = 0; lane < BattleEngine.LANES; lane++) {
                if (engine.isOugirInLane(lane) && age[lane] >= 0) {
                    age[lane] += TICK_MS;
                    if (age[lane] >= lifetime[lane]) {        // it reached the pond
                        engine.ougirEscaped(lane);
                        app.getSfx().play("pond_hit");
                        age[lane] = -1;
                    }
                }
            }
            if (engine.isLost()) {
            	app.getSfx().play("lose");
                phase = Phase.LOST;
                phaseTicks = 0;
            } else if (engine.isWon()) {
            	app.getSfx().play("victory");
                if (!wasGuardian) {
                    app.getUsers().makeGuardian(app.getCurrentUser());   // the first win is saved on the account
                }
                phase = Phase.WON;
                phaseTicks = 0;
            } else if (engine.isWaveCleared()) {
            	app.getSfx().play("wave_clear");
                phase = Phase.WAVE_CLEARED;
                phaseTicks = 0;
            }
        } else {
            phaseTicks++;
            if (phase == Phase.WAVE_CLEARED && phaseTicks >= 15) {
                engine.startNextWave();
                app.getMusic().setWave(engine.getWave());          // the wave music gets louder
                spawnCounter = 0;
                phase = Phase.PLAYING;
            } else if (phase == Phase.WON && phaseTicks >= 30) {
                timer.stop();
                app.startCounting();                               // this also ends the fight music
            } else if (phase == Phase.LOST && phaseTicks >= 30) {
                startBattle();
            }
        }
        repaint();
    }

    /** Where an Ougir is drawn vertically, from how long it has been walking. */
    private int ougirY(int ageMs, int lifetimeMs, int size) {
        int endY = getHeight() - AREA_BOTTOM_MARGIN - GUARDIAN_SIZE - size + 20;
        double fraction = lifetimeMs <= 0 ? 0 : Math.max(0, Math.min(1.0, (double) ageMs / lifetimeMs));
        return AREA_TOP + (int) (fraction * (endY - AREA_TOP));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        int w = getWidth();
        int h = getHeight();
        int left = 36;
        int right = w - 36;
        int top = AREA_TOP;
        int bottom = h - AREA_BOTTOM_MARGIN;
        int laneW = (right - left) / BattleEngine.LANES;
        SceneBackground.paintScene(g2, w, h, frameTick * 2);

        // top bar: rank and name, wave, pond health
        g2.setFont(Theme.BOLD);
        g2.setColor(Theme.TEXT);
        g2.drawString((wasGuardian ? "Sacred Pond Guardian " : "Apprentice ") + app.getCurrentUser(), left, 40);
        g2.setFont(Theme.HEADING);
        g2.setColor(Theme.GOLD);
        drawCentered(g2, "Wave " + Math.max(1, engine.getWave()) + " of " + BattleEngine.TOTAL_WAVES, w / 2, 42);
        StringBuilder pond = new StringBuilder("Pond: ");
        for (int i = 0; i < BattleEngine.MAX_POND_HEALTH; i++) {
            pond.append(i < engine.getPondHealth() ? "\u25CF " : "\u25CB ");
        }
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(pond.toString(), right - fm.stringWidth(pond.toString()), 42);

        // the pond with its lanes
        g2.setPaint(new GradientPaint(0, top, new Color(0x26164E), 0, bottom, new Color(0x4A2C7A)));
        g2.fillRoundRect(left, top, right - left, bottom - top, 28, 28);
        g2.setColor(new Color(244, 201, 93, 40));                        // the guardian's lane is highlighted
        g2.fillRect(left + laneW * engine.getGuardianLane(), top + 2, laneW, bottom - top - 4);
        g2.setColor(new Color(156, 132, 204, 150));
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[] { 9f, 9f }, 0f));
        for (int i = 1; i < BattleEngine.LANES; i++) {
            g2.drawLine(left + laneW * i, top + 8, left + laneW * i, bottom - 8);
        }
        g2.setStroke(new BasicStroke(4));
        g2.setColor(Theme.GOLD);
        g2.drawRoundRect(left, top, right - left, bottom - top, 28, 28);
        g2.setFont(Theme.BOLD);
        g2.setColor(Theme.MUTED);
        for (int i = 0; i < BattleEngine.LANES; i++) {
            drawCentered(g2, String.valueOf(i + 1), left + laneW * i + laneW / 2, top + 24);
        }

        // Ougirs: defeat animation, or walking / attack-walking with a time bar
        Font tagFont = new Font(Font.SANS_SERIF, Font.BOLD, 12);
        for (int lane = 0; lane < BattleEngine.LANES; lane++) {
            int cx = left + laneW * lane + laneW / 2;
            if (defeatTick[lane] >= 0) {
                int frame = Math.min(DEFEAT_FRAMES - 1, defeatTick[lane] / 2);
                int s = defeatSize[lane];
                g2.drawImage(defeat[frame], cx - s / 2, defeatY[lane], s, s, null);
            }
            if (engine.isOugirInLane(lane) && age[lane] >= 0) {
                OugirType type = engine.getType(lane);
                int size = sizeOf(type);
                int y = ougirY(age[lane], lifetime[lane], size);
                boolean attacking = age[lane] > lifetime[lane] * 0.7;
                Image[] frames = attacking ? attackFrames : walk;
                int speed = type == OugirType.FAST ? 1 : 2;               // fast ones animate faster
                g2.drawImage(frames[(frameTick / speed) % frames.length], cx - size / 2, y, size, size, null);
                if (hitFlash[lane] > 0) {                                   // a hit that did not defeat it
                    g2.setColor(new Color(255, 255, 255, 110));
                    g2.fillOval(cx - size / 2 + 10, y + 10, size - 20, size - 20);
                }
                g2.setFont(tagFont);
                if (type == OugirType.FAST) {
                    g2.setColor(Theme.PINK);
                    drawCentered(g2, "FAST", cx, y + 10);
                } else if (type == OugirType.TOUGH) {
                    g2.setColor(Theme.GOLD);
                    drawCentered(g2, engine.getHitsLeft(lane) >= 2 ? "TOUGH \u25CF\u25CF" : "TOUGH \u25CF", cx, y + 10);
                }
                double remaining = 1.0 - (double) age[lane] / lifetime[lane];   // time bar under the Ougir
                g2.setColor(new Color(30, 18, 64));
                g2.fillRoundRect(cx - 40, y + size, 80, 8, 4, 4);
                g2.setColor(remaining < 0.35 ? Theme.PINK : Theme.GOLD);
                g2.fillRoundRect(cx - 40, y + size, (int) (80 * remaining), 8, 4, 4);
            }
        }

        // the guardian and his recharge bar
        int gcx = left + laneW * engine.getGuardianLane() + laneW / 2;
        g2.drawImage(guardianImage, gcx - GUARDIAN_SIZE / 2, bottom - GUARDIAN_SIZE - 10, GUARDIAN_SIZE, GUARDIAN_SIZE, null);
        if (cooldown > 0) {
            g2.setColor(Theme.PINK);
            g2.fillRoundRect(gcx - 35, bottom - 9, (int) (70.0 * cooldown / MISS_COOLDOWN), 5, 3, 3);
        }

        // bottom lines
        g2.setFont(Theme.BOLD);
        g2.setColor(Theme.TEXT);
        g2.drawString("Ougirs left: " + engine.getOugirsLeft(), left, h - 78);
        String defeated = "Defeated: " + engine.getDefeatedTotal();
        g2.drawString(defeated, right - g2.getFontMetrics().stringWidth(defeated), h - 78);
        g2.setColor(Theme.GOLD);
        String message = WAVE_TEXT[waveIndex()];
        if (phase == Phase.WAVE_CLEARED) {
            message = "Wave cleared!";
        } else if (phase == Phase.WON) {
            message = wasGuardian ? "The pond is safe, Guardian!" : "You are now a Sacred Pond Guardian!";
        } else if (phase == Phase.LOST) {
            message = "The pond is lost... try again";
        }
        drawCentered(g2, message, w / 2, h - 78);
        g2.setFont(Theme.BODY);
        g2.setColor(Theme.MUTED);
        drawCentered(g2, "\u2190 \u2192  move      Space  attack      Esc  leave      F2  music", w / 2, h - 42);
        g2.dispose();
    }

    private void drawCentered(Graphics2D g2, String text, int centerX, int baselineY) {
        g2.drawString(text, centerX - g2.getFontMetrics().stringWidth(text) / 2, baselineY);
    }
}