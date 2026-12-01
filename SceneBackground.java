package spiritpond.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.util.Random;

import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The night scene behind every screen: stars, moon, mountains, a temple, and the sacred pond
 * with ripples, lotus flowers and floating soul lights. A screen becomes "a place in the game"
 * just by extending this class. The animation clock only runs while the screen is visible.
 */
public class SceneBackground extends JPanel {
    private static final float[][] STAR_DATA = makeStars(70);   // x, y (fractions) and a twinkle phase

    private int tick;
    private final Timer animator = new Timer(60, e -> {
        tick++;
        repaint();
    });

    public SceneBackground() {
        setOpaque(true);
        // EVENT: start the clock when the screen appears, stop it when another screen replaces it
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    animator.start();
                } else {
                    animator.stop();
                }
            }
        });
    }

    /** Animation clock for subclasses that draw their own moving things. */
    protected int getTick() {
        return tick;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        paintScene(g2, getWidth(), getHeight(), tick);
        g2.dispose();
    }

    private static float[][] makeStars(int count) {
        Random random = new Random(5);
        float[][] stars = new float[count][3];
        for (float[] star : stars) {
            star[0] = random.nextFloat();
            star[1] = random.nextFloat() * 0.55f;
            star[2] = random.nextFloat() * 6.28f;
        }
        return stars;
    }

    /** Draws the whole scene. Also used by the battle screen. */
    public static void paintScene(Graphics2D g2, int w, int h, int tick) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int horizon = (int) (h * 0.74);

        // sky
        g2.setPaint(new LinearGradientPaint(0, 0, 0, horizon, new float[] { 0f, 0.6f, 1f },
                new Color[] { new Color(0x0E0824), new Color(0x2B1B4D), new Color(0x4A2A6E) }));
        g2.fillRect(0, 0, w, horizon + 1);

        // twinkling stars
        for (float[] star : STAR_DATA) {
            int alpha = (int) (150 + 90 * Math.sin(tick * 0.07 + star[2]));
            g2.setColor(new Color(243, 236, 255, Math.max(40, Math.min(255, alpha))));
            int size = star[2] > 4 ? 3 : 2;
            g2.fillOval((int) (star[0] * w), (int) (star[1] * h), size, size);
        }

        // moon
        int mx = (int) (w * 0.80);
        int my = (int) (h * 0.17);
        int mr = (int) (h * 0.07);
        glow(g2, mx, my, mr * 3, new Color(244, 201, 93, 70));
        g2.setColor(new Color(255, 240, 190));
        g2.fillOval(mx - mr, my - mr, mr * 2, mr * 2);

        // mountains
        int[] px = { 0, (int) (w * .12), (int) (w * .25), (int) (w * .40), (int) (w * .56),
                (int) (w * .72), (int) (w * .86), w, w, 0 };
        int[] py = { (int) (h * .62), (int) (h * .50), (int) (h * .60), (int) (h * .46), (int) (h * .60),
                (int) (h * .48), (int) (h * .58), (int) (h * .52), horizon, horizon };
        g2.setColor(new Color(0x1A0F36));
        g2.fillPolygon(px, py, px.length);

        drawTemple(g2, (int) (w * 0.17), horizon, h, tick);

        // the sacred pond
        g2.setPaint(new LinearGradientPaint(0, horizon, 0, h, new float[] { 0f, 1f },
                new Color[] { new Color(0x5B3F9A), new Color(0x1A0F3A) }));
        g2.fillRect(0, horizon, w, h - horizon);

        // the moon's shimmering reflection
        int pondH = h - horizon;
        for (int i = 0; i < 7; i++) {
            int width = 44 - i * 5;
            int x = mx + (int) (Math.sin(tick * 0.08 + i) * (6 + i * 3));
            int y = horizon + 8 + i * (pondH / 8);
            g2.setColor(new Color(255, 240, 190, Math.max(10, 95 - i * 12)));
            g2.fillRoundRect(x - width / 2, y, width, 3, 3, 3);
        }

        // ripples that spread and fade
        double[] rx = { 0.25, 0.58, 0.82 };
        double[] ry = { 0.55, 0.78, 0.40 };
        g2.setStroke(new BasicStroke(1.5f));
        for (int i = 0; i < rx.length; i++) {
            int r = (int) ((tick * 0.5 + i * 20) % 60);
            g2.setColor(new Color(205, 187, 255, Math.max(0, 150 - r * 5 / 2)));
            int cx = (int) (w * rx[i]);
            int cy = horizon + (int) (pondH * ry[i]);
            g2.drawOval(cx - r, cy - r / 3, r * 2, r * 2 / 3);
        }

        // lily pads and lotus flowers, bobbing gently
        double[] lx = { 0.12, 0.34, 0.66, 0.90, 0.50 };
        double[] ly = { 0.30, 0.62, 0.45, 0.70, 0.88 };
        for (int i = 0; i < lx.length; i++) {
            int cx = (int) (w * lx[i]);
            int cy = horizon + (int) (pondH * ly[i]) + (int) (Math.sin(tick * 0.05 + i) * 2);
            g2.setColor(new Color(0x2F6B5A));
            g2.fillOval(cx - 32, cy - 8, 64, 16);
            if (i % 2 == 0) {
                lotus(g2, cx, cy - 2);
            }
        }

        // soul lights drifting up from the pond
        double[] ox = { 0.10, 0.22, 0.38, 0.52, 0.64, 0.76, 0.88, 0.30 };
        double[] speed = { 0.6, 0.8, 0.5, 0.7, 0.9, 0.55, 0.75, 0.65 };
        double[] offset = { 0.0, 0.3, 0.6, 0.1, 0.8, 0.45, 0.2, 0.7 };
        double travel = h * 0.85;
        for (int i = 0; i < ox.length; i++) {
            double p = ((tick * speed[i] * 1.2 + offset[i] * travel) % travel) / travel;   // 0 = pond, 1 = sky
            int x = (int) (w * ox[i] + Math.sin(tick * 0.04 + i) * 14);
            int y = (int) (h * 0.95 - p * travel);
            int alpha = Math.max(0, Math.min(255, (int) (220 * Math.sin(Math.PI * p))));
            glow(g2, x, y, 22, new Color(205, 187, 255, alpha));
            g2.setColor(new Color(255, 255, 255, alpha));
            g2.fillOval(x - 3, y - 3, 6, 6);
        }
    }

    /** A temple with three roofs, glowing windows and two swaying lanterns. */
    private static void drawTemple(Graphics2D g2, int cx, int baseY, int h, int tick) {
        int u = Math.max(4, h / 100);
        Color dark = new Color(0x120A28);
        g2.setColor(dark);
        int platTop = baseY - 3 * u;
        g2.fillRect(cx - 15 * u, platTop, 30 * u, 3 * u);
        int y1 = platTop - 14 * u;
        g2.fillRect(cx - 9 * u, y1, 18 * u, 14 * u);
        g2.fillPolygon(new int[] { cx - 15 * u, cx - 9 * u, cx + 9 * u, cx + 15 * u },
                new int[] { y1 + u, y1 - 5 * u, y1 - 5 * u, y1 + u }, 4);
        int y2 = y1 - 5 * u - 8 * u;
        g2.fillRect(cx - 6 * u, y2, 12 * u, 8 * u + 1);
        g2.fillPolygon(new int[] { cx - 11 * u, cx - 6 * u, cx + 6 * u, cx + 11 * u },
                new int[] { y2 + u, y2 - 4 * u, y2 - 4 * u, y2 + u }, 4);
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine(cx, y2 - 4 * u, cx, y2 - 10 * u);

        // glowing windows and door
        int alpha = (int) (190 + 50 * Math.sin(tick * 0.09));
        glow(g2, cx, y1 + 8 * u, 9 * u, new Color(244, 201, 93, 40));
        g2.setColor(new Color(244, 201, 93, alpha));
        g2.fillRect(cx - 7 * u, y1 + 3 * u, 2 * u, 3 * u);
        g2.fillRect(cx + 5 * u, y1 + 3 * u, 2 * u, 3 * u);
        g2.fillRoundRect(cx - u, y1 + 6 * u, 2 * u, 8 * u, 6, 6);
        g2.fillRect(cx - u, y2 + 2 * u, 2 * u, 3 * u);

        // two lantern posts with swaying lanterns
        for (int side = -1; side <= 1; side += 2) {
            int lx = cx + side * 18 * u + (int) (Math.sin(tick * 0.05 + side) * 3);
            g2.setColor(dark);
            g2.fillRect(cx + side * 18 * u - 1, platTop - 12 * u, 3, 12 * u);
            glow(g2, lx, platTop - 10 * u, 5 * u, new Color(244, 201, 93, 120));
            g2.setColor(new Color(244, 201, 93));
            g2.fillOval(lx - u, platTop - 11 * u, 2 * u, 3 * u);
        }
    }

    private static void lotus(Graphics2D g2, int cx, int cy) {
        g2.setColor(new Color(0xE67FAE));
        g2.fillOval(cx - 15, cy - 14, 12, 20);
        g2.fillOval(cx + 3, cy - 14, 12, 20);
        g2.setColor(new Color(0xF29BC0));
        g2.fillOval(cx - 6, cy - 20, 12, 26);
    }

    /** A soft round glow that fades out toward its edge. */
    private static void glow(Graphics2D g2, int cx, int cy, int radius, Color color) {
        Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);
        g2.setPaint(new RadialGradientPaint(cx, cy, radius, new float[] { 0f, 1f }, new Color[] { color, clear }));
        g2.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
    }
}