package spiritpond.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

/** Loads a picture from the images folder and scales it to a square size. */
public final class SpriteLoader {
    private SpriteLoader() { }

    /** If the file is missing, a coloured box is returned so the game never crashes. */
    public static Image load(String name, int size) {
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        try {
            BufferedImage source = ImageIO.read(new File("images/" + name));
            if (source == null) {
                throw new IOException("Unreadable image");
            }
            g.drawImage(source, 0, 0, size, size, null);
        } catch (IOException e) {
            g.setColor(new Color(0x9C84CC));
            g.fillRoundRect(0, 0, size, size, 16, 16);
            g.setColor(Color.WHITE);
            g.drawString(name, 4, size / 2);
        }
        g.dispose();
        return out;
    }
}