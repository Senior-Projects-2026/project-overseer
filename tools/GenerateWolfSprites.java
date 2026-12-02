import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Generates the repository's 8-bit-compatible wolf sheet (6 columns x 16 rows of 32px frames). */
public final class GenerateWolfSprites {
    private static final int FRAME = 32;
    private static final int COLUMNS = 6;
    private static final int ROWS = 16;
    private static final Color TRANSPARENT = new Color(0, 0, 0, 0);
    private static final Color OUTLINE = new Color(31, 34, 42);
    private static final Color FUR = new Color(105, 119, 137);
    private static final Color LIGHT_FUR = new Color(171, 184, 194);
    private static final Color EYE = new Color(239, 197, 70);
    private static final Color HURT = new Color(183, 69, 65);

    public static void main(String[] args) throws Exception {
        BufferedImage sheet = new BufferedImage(FRAME * COLUMNS, FRAME * ROWS, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = sheet.createGraphics();
        graphics.setBackground(TRANSPARENT);
        graphics.clearRect(0, 0, sheet.getWidth(), sheet.getHeight());

        // Rows follow the player sheet convention: a directional pair can share a state.
        for (int column = 0; column < COLUMNS; column++) {
            wolf(graphics, column, 0, column, false, false);  // idle down
            wolf(graphics, column, 1, column, true, false);   // idle up
            wolf(graphics, column, 2, column, false, false);  // walk down
            wolf(graphics, column, 3, column, true, false);   // walk up
            wolf(graphics, column, 4, column, false, true);   // attack down
            wolf(graphics, column, 5, column, true, true);    // attack up
            wolf(graphics, column, 6, column, false, false);  // hurt
            wolf(graphics, column, 7, column, true, false);
            wolf(graphics, column, 8, column, false, false);  // death sequence
            wolf(graphics, column, 9, column, true, false);
        }
        graphics.dispose();

        File output = new File("assets/entities/wolf-sprites.png");
        File parent = output.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) throw new IllegalStateException("Could not create " + parent);
        ImageIO.write(sheet, "png", output);
    }

    private static void wolf(Graphics2D g, int column, int row, int phase, boolean facingUp, boolean attacking) {
        int x = column * FRAME;
        int y = row * FRAME;
        if (row == 8 || row == 9) {
            death(g, x, y, phase);
            return;
        }
        boolean hurt = row == 6 || row == 7;
        Color coat = hurt && phase % 3 == 0 ? HURT : FUR;
        int legOffset = phase % 2 == 0 ? 0 : 2;
        g.setColor(OUTLINE);
        g.fillRect(x + 5, y + 9, 18, 12);
        g.fillRect(x + 20, y + 7, 8, 10);
        g.fillRect(x + 20, y + 4, 3, 5);
        g.fillRect(x + 25, y + 4, 3, 5);
        g.fillRect(x + 7, y + 19 + legOffset, 4, 7);
        g.fillRect(x + 17, y + 19 + (2 - legOffset), 4, 7);
        g.setColor(coat);
        g.fillRect(x + 6, y + 10, 16, 10);
        g.fillRect(x + 21, y + 8, 6, 7);
        g.fillRect(x + 21, y + 5, 1, 3);
        g.fillRect(x + 26, y + 5, 1, 3);
        g.fillRect(x + 8, y + 20 + legOffset, 2, 5);
        g.fillRect(x + 18, y + 20 + (2 - legOffset), 2, 5);
        g.setColor(LIGHT_FUR);
        g.fillRect(x + 22, y + 9, 4, 3);
        g.fillRect(x + 8, y + 11, 5, 2);
        if (!facingUp) {
            g.setColor(EYE);
            g.fillRect(x + 25, y + 12, 1, 1);
        }
        if (attacking) {
            g.setColor(OUTLINE);
            g.fillRect(x + 27, y + 8, 4, 3);
        }
    }

    private static void death(Graphics2D g, int x, int y, int phase) {
        int width = 8 + Math.min(phase, 5) * 3;
        g.setColor(OUTLINE);
        g.fillRect(x + 6, y + 12, width, 7);
        g.setColor(FUR);
        g.fillRect(x + 7, y + 13, width - 2, 5);
        if (phase < 3) {
            g.setColor(EYE);
            g.fillRect(x + width + 4, y + 13, 1, 1);
        }
    }
}
