import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.File;
import java.nio.file.Path;

import javax.imageio.ImageIO;

/**
 * The special flat's inventory icon, drawn by hand at 16x16 in the style of the ported stock icons:
 * a dark silhouette with a coloured band. A steel flat in olive with a hazard stripe along the deck
 * and the Gadget's dark sphere on its cradle.
 *
 * <pre>java NukeIcon &lt;assets/tc/textures/item/trains&gt;</pre>
 */
public final class NukeIcon {

    private static final int CLEAR = 0x00000000;
    private static final int OUTLINE = 0xFF17191A;
    private static final int OLIVE = 0xFF4D5638;
    private static final int OLIVE_DARK = 0xFF3A412A;
    private static final int DECK = 0xFF5F6265;
    private static final int STEEL = 0xFF44474A;
    private static final int BOMB = 0xFF20242A;
    private static final int BOMB_LIGHT = 0xFF454B55;
    private static final int YELLOW = 0xFFD9B21F;
    private static final int WHEEL = 0xFF101112;

    private NukeIcon() {}

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "../../src/main/resources/assets/tc/textures/item/trains");
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                img.setRGB(x, y, CLEAR);
            }
        }

        // the frame: a low steel band with a hazard stripe along its top edge
        rect(img, 1, 8, 14, 2, OLIVE_DARK);
        rect(img, 1, 6, 14, 2, OUTLINE);
        rect(img, 1, 6, 14, 1, YELLOW);
        rect(img, 2, 8, 12, 1, OLIVE);

        // the couplers at either end
        rect(img, 0, 8, 1, 1, OUTLINE);
        rect(img, 15, 8, 1, 1, OUTLINE);

        // the two bogies
        rect(img, 2, 10, 4, 2, OUTLINE);
        rect(img, 10, 10, 4, 2, OUTLINE);
        rect(img, 3, 12, 2, 1, WHEEL);
        rect(img, 11, 12, 2, 1, WHEEL);

        // the deck plate under the bomb, lighter than the frame
        rect(img, 5, 7, 6, 1, DECK);
        rect(img, 5, 7, 6, 1, STEEL);

        // the Gadget: a dark sphere on its cradle, with one highlight
        rect(img, 6, 3, 4, 4, BOMB);
        rect(img, 5, 4, 6, 2, BOMB);
        rect(img, 7, 2, 2, 1, BOMB);
        img.setRGB(7, 4, BOMB_LIGHT);
        img.setRGB(9, 3, BOMB_LIGHT);

        // the firing desk at the near end
        rect(img, 12, 4, 2, 3, OLIVE_DARK);
        img.setRGB(12, 3, YELLOW);

        File file = out.resolve("train_special_flat_gadget.png").toFile();
        ImageIO.write(img, "PNG", file);
        System.out.println("wrote " + file);
    }

    private static void rect(BufferedImage img, int x, int y, int w, int h, int colour) {
        for (int j = y; j < y + h && j < 16; j++) {
            for (int i = x; i < x + w && i < 16; i++) {
                if (i >= 0 && j >= 0) {
                    img.setRGB(i, j, colour);
                }
            }
        }
    }
}
