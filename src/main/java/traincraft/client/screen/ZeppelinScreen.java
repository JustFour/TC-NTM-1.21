package traincraft.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import traincraft.Traincraft;
import traincraft.vehicle.entity.ZeppelinEntity;
import traincraft.vehicle.inventory.ZeppelinMenu;

public class ZeppelinScreen extends AbstractContainerScreen<ZeppelinMenu> {

    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "textures/gui/gui_zeppelin.png");
    private static final int SHEET = 256;
    private static final int LABEL_COLOUR = 0xFF404040;

    private final ZeppelinEntity zeppelin;

    public ZeppelinScreen(ZeppelinMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.zeppelin = menu.zeppelin();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, zeppelin.getDisplayName().getString(), 60, 6, LABEL_COLOUR, false);
        graphics.drawString(font, "Cargo:", 36, 22, LABEL_COLOUR, false);
        graphics.drawString(font, "Inventory", 8, imageHeight - 96 + 2, LABEL_COLOUR, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight, SHEET, SHEET);
        int level = zeppelin.getFuel() * 12 / ZeppelinEntity.MAX_FUEL;
        if (level > 0) {
            graphics.blit(BACKGROUND, leftPos + 8, topPos + 48 - level, 176, 12 - level, 14, level + 2, SHEET, SHEET);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
