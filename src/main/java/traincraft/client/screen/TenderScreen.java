package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import traincraft.vehicle.entity.TenderEntity;
import traincraft.vehicle.inventory.TenderMenu;

/** The tender: water to the left with its gauge to the right, and the fuel it carries between. */
public class TenderScreen extends FreightScreen<TenderMenu> {

    private static final int GAUGE_X = 144, GAUGE_Y = 18, GAUGE_W = 16, GAUGE_H = 52;

    private final TenderEntity tender;

    public TenderScreen(TenderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 166);
        this.tender = menu.tender();
    }

    @Override
    protected String stockNoun() {
        return "tender";
    }

    private double water() {
        int capacity = tender.getTankCapacity();
        return capacity <= 0 ? 0.0 : Math.min(1.0, (double) tender.getWater() / capacity);
    }

    @Override
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        int x = l + GAUGE_X, y = t + GAUGE_Y;
        g.fill(x - 1, y - 1, x + GAUGE_W + 1, y + GAUGE_H + 1, Dash.WELL);
        Dash.outline(g, x - 1, y - 1, GAUGE_W + 2, GAUGE_H + 2, Dash.EDGE);
        int level = (int) Math.round(water() * GAUGE_H);
        if (level > 0) {
            g.fill(x, y + GAUGE_H - level, x + GAUGE_W, y + GAUGE_H, Dash.BLUE);
            g.fill(x, y + GAUGE_H - level, x + GAUGE_W, y + GAUGE_H - level + 1, Dash.lighter(Dash.BLUE));
        }
        for (int mark = 1; mark < 4; mark++) {
            int my = y + GAUGE_H - mark * GAUGE_H / 4;
            g.fill(x, my, x + 3, my + 1, 0x80FFFFFF);
        }
        Slot water = menu.getSlot(0);
        Dash.text(g, font, Dash.tr("gui.tc.loco.water"), l + water.x - 1, t + water.y - 11, Dash.DIM);
    }

    @Override
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(Dash.tr("gui.tc.loco.water"), tender.getWater() + "/" + tender.getTankCapacity() + " mB", water(), Dash.BLUE,
                tender.getWater() <= 0 ? Dash.RED : Dash.TEXT));
        int used = 0;
        int total = 0;
        for (Slot slot : menu.slots) {
            if (slot.container != tender || slot.getContainerSlot() == TenderEntity.WATER_SLOT) continue;
            total++;
            if (slot.hasItem()) used++;
        }
        rows.add(new Row(Dash.tr("gui.tc.loco.fuel"), Dash.tr("gui.tc.stock.slots", used, total),
                total == 0 ? 0.0 : (double) used / total, Dash.ORANGE, used == 0 ? Dash.RED : Dash.TEXT));
        rows.add(massRow());
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        if (inside(mouseX, mouseY, GAUGE_X - 1, GAUGE_Y - 1, GAUGE_W + 2, GAUGE_H + 2)) {
            graphics.renderTooltip(font,
                    Component.literal(Dash.tr("gui.tc.loco.water") + ": " + tender.getWater() + " / " + tender.getTankCapacity() + " mB"),
                    mouseX, mouseY);
        }
    }
}
