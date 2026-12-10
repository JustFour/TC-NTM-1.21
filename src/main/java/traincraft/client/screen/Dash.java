package traincraft.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The dark control-desk look the locomotive screen and the driving HUD share: flat panels, framed
 * cards, labelled bars. Everything is drawn in code, so it stays crisp at any GUI scale.
 */
public final class Dash {
    public static final int BACKGROUND = 0xF0171A1E;
    public static final int CARD = 0xFF21252B;
    public static final int EDGE = 0xFF363C45;
    public static final int WELL = 0xFF0F1114;
    public static final int TEXT = 0xFFE8EAED;
    public static final int DIM = 0xFF8B949E;
    public static final int AMBER = 0xFFFFB020;
    public static final int GREEN = 0xFF3FCF6E;
    public static final int RED = 0xFFE5484D;
    public static final int BLUE = 0xFF4AA3FF;
    public static final int ORANGE = 0xFFFF7A1A;
    /** A lamp that is off: there, but dark. */
    public static final int LAMP_OFF = 0xFF3A3F46;

    private Dash() {}

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, BACKGROUND);
        outline(g, x, y, w, h, EDGE);
    }

    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CARD);
        outline(g, x, y, w, h, EDGE);
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + h - 1, x + w, y + h, colour);
        g.fill(x, y, x + 1, y + h, colour);
        g.fill(x + w - 1, y, x + w, y + h, colour);
    }

    /** A horizontal gauge, filled from the left to {@code fraction} of its width. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int colour) {
        g.fill(x, y, x + w, y + h, WELL);
        int filled = (int) Math.round(Mth.clamp(fraction, 0.0, 1.0) * w);
        if (filled > 0) {
            g.fill(x, y, x + filled, y + h, colour);
            // a lighter top edge, so the fill reads as lit rather than flat
            g.fill(x, y, x + filled, y + 1, lighter(colour));
        }
    }

    /** The marker a gauge shows a target with: a tick through the bar, notched above and below. */
    public static void marker(GuiGraphics g, int x, int y, int w, int h, double fraction, int colour) {
        int at = x + (int) Math.round(Mth.clamp(fraction, 0.0, 1.0) * (w - 1));
        g.fill(at, y - 2, at + 1, y + h + 2, colour);
        g.fill(at - 1, y - 2, at + 2, y - 1, colour);
        g.fill(at - 1, y + h + 1, at + 2, y + h + 2, colour);
    }

    /** The well a slot's item sits in. {@code x, y} are the item's own corner, as the menu has it. */
    public static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, WELL);
        outline(g, x - 1, y - 1, 18, 18, EDGE);
    }

    /** A small status lamp. */
    public static void lamp(GuiGraphics g, int x, int y, int colour) {
        g.fill(x, y, x + 4, y + 4, colour);
        if (colour != LAMP_OFF) g.fill(x, y, x + 4, y + 1, lighter(colour));
    }

    public static void text(GuiGraphics g, Font font, String s, int x, int y, int colour) {
        g.drawString(font, s, x, y, colour, false);
    }

    public static void textRight(GuiGraphics g, Font font, String s, int right, int y, int colour) {
        g.drawString(font, s, right - font.width(s), y, colour, false);
    }

    public static void textCentred(GuiGraphics g, Font font, String s, int centre, int y, int colour) {
        g.drawString(font, s, centre - font.width(s) / 2, y, colour, false);
    }

    /** Text at twice the size, for the one figure that has to be read at a glance. */
    public static void big(GuiGraphics g, Font font, String s, int x, int y, int colour) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(2.0F, 2.0F, 1.0F);
        g.drawString(font, s, 0, 0, colour, false);
        g.pose().popPose();
    }

    public static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    static int lighter(int colour) {
        int r = Math.min(255, ((colour >> 16) & 0xFF) + 40);
        int gr = Math.min(255, ((colour >> 8) & 0xFF) + 40);
        int b = Math.min(255, (colour & 0xFF) + 40);
        return colour & 0xFF000000 | r << 16 | gr << 8 | b;
    }
}
