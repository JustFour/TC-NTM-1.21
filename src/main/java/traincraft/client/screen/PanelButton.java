package traincraft.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A flat button for the control desk, with an optional status lamp before its label. */
public class PanelButton extends AbstractButton {

    /** No lamp at all, as against {@link Dash#LAMP_OFF}, a lamp that is dark. */
    public static final int NO_LAMP = 0;

    private final int lamp;
    private final Runnable action;

    public PanelButton(int x, int y, int width, int height, Component label, int lamp, Runnable action) {
        super(x, y, width, height, label);
        this.lamp = lamp;
        this.action = action;
    }

    public PanelButton(int x, int y, int width, int height, Component label, Runnable action) {
        this(x, y, width, height, label, NO_LAMP, action);
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int fill = !active ? 0xFF1B1E22 : isHoveredOrFocused() ? 0xFF353B45 : 0xFF2A2F36;
        g.fill(x, y, x + width, y + height, fill);
        boolean lit = lamp != NO_LAMP && lamp != Dash.LAMP_OFF;
        Dash.outline(g, x, y, width, height, lit ? lamp : active && isHoveredOrFocused() ? 0xFF59616C : Dash.EDGE);
        var font = Minecraft.getInstance().font;
        int textColour = active ? Dash.TEXT : Dash.DIM;
        int textY = y + (height - 8) / 2;
        if (lamp != NO_LAMP) {
            Dash.lamp(g, x + 3, y + (height - 4) / 2, lamp);
            int room = width - 10;
            String label = fit(font, getMessage().getString(), room);
            Dash.textCentred(g, font, label, x + 9 + room / 2, textY, textColour);
        } else {
            Dash.textCentred(g, font, fit(font, getMessage().getString(), width - 4), x + width / 2, textY, textColour);
        }
    }

    private static String fit(net.minecraft.client.gui.Font font, String s, int room) {
        if (font.width(s) <= room) return s;
        return font.plainSubstrByWidth(s, room - font.width(".")) + ".";
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
