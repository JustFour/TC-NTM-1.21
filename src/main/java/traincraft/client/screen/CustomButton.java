package traincraft.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import traincraft.Traincraft;

public class CustomButton extends AbstractButton {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "textures/gui/custombutton.png");

    private static final int SHEET = 256;

    private final ResourceLocation texture;
    private final int u;
    private final int v;
    private final int hoverU;
    private final Runnable action;

    public CustomButton(
            int x,
            int y,
            int width,
            int height,
            int u,
            int v,
            Component narration,
            Runnable action) {
        this(TEXTURE, x, y, width, height, u, v, u, narration, action);
    }

    public CustomButton(
            ResourceLocation texture,
            int x,
            int y,
            int width,
            int height,
            int u,
            int v,
            int hoverU,
            Component narration,
            Runnable action) {
        super(x, y, width, height, narration);
        this.texture = texture;
        this.u = u;
        this.v = v;
        this.hoverU = hoverU;
        this.action = action;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(
            GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(
                texture,
                getX(),
                getY(),
                isHoveredOrFocused() ? hoverU : u,
                v,
                width,
                height,
                SHEET,
                SHEET);
        RenderSystem.disableBlend();
    }

    @Override
    protected void updateWidgetNarration(
            net.minecraft.client.gui.narration.NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
