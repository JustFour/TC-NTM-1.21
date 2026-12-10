package traincraft.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import traincraft.production.MachineKind;
import traincraft.production.MachineMenu;

public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private final ResourceLocation texture;
    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = menu.machine.kind.assembly() ? 256 : 166;
        texture = ResourceLocation.fromNamespaceAndPath("tc", "textures/gui/" + menu.machine.kind.texture + ".png");
        inventoryLabelY = imageHeight - 94;
    }
    private void blit(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(texture, leftPos+x, topPos+y, u,v,w,h,256,256);
        RenderSystem.disableBlend();
    }
    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        blit(g,0,0,0,0,imageWidth,imageHeight);
        var kind = menu.machine.kind;
        if (!kind.instantaneous()) {
            int burn = menu.data.get(2) == 0 ? 0 : Math.clamp(menu.data.get(1)*12/menu.data.get(2), 0, 12);
            if (burn > 0) {
                blit(g,56,48-burn,176,12-burn,14,burn+2);
                if (kind == MachineKind.HEARTH) blit(g,36,48-burn,176,12-burn,14,burn+2);
            }
            if (kind == MachineKind.HEARTH) blit(g,79,34,176,14,Math.clamp(menu.data.get(0)*24/1000,0,24)+1,16);
            else {
                blit(g,87,36,184,15,Math.clamp(menu.data.get(0)*22/400,0,22),41);
                int h = Math.clamp(menu.data.get(3)*50/30000,0,50);
                blit(g,145,57-h,177,107-h,18,h);
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
