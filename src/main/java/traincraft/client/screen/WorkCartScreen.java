package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import traincraft.vehicle.entity.WorkCartEntity;
import traincraft.vehicle.inventory.WorkCartMenu;

/** The work cart's furnace: what goes in above the fire, what comes out to the right. */
public class WorkCartScreen extends FreightScreen<WorkCartMenu> {

    // Where the furnace's flame and arrow go, between its slots.
    private static final int FLAME_X = 57, FLAME_Y = 37, FLAME_W = 14, FLAME_H = 13;
    private static final int ARROW_X = 80, ARROW_Y = 41, ARROW_W = 24;

    private final WorkCartEntity cart;

    public WorkCartScreen(WorkCartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 166);
        this.cart = menu.cart();
    }

    @Override
    protected String stockNoun() {
        return "work cart";
    }

    @Override
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        // the fire: a column that burns down
        int fx = l + FLAME_X, fy = t + FLAME_Y;
        g.fill(fx + 3, fy, fx + FLAME_W - 3, fy + FLAME_H, Dash.WELL);
        if (cart.isBurning()) {
            int flame = Math.min(FLAME_H, cart.burnRemaining(FLAME_H));
            g.fill(fx + 3, fy + FLAME_H - flame, fx + FLAME_W - 3, fy + FLAME_H, Dash.ORANGE);
            g.fill(fx + 5, fy + FLAME_H - flame + 2, fx + FLAME_W - 5, fy + FLAME_H, Dash.AMBER);
        }
        // the arrow: a bar that fills as the item cooks, with a head
        int ax = l + ARROW_X, ay = t + ARROW_Y;
        Dash.bar(g, ax, ay, ARROW_W - 4, 4, cart.cookProgress(1000) / 1000.0, Dash.AMBER);
        int head = cart.cookProgress(1000) >= 1000 ? Dash.AMBER : Dash.WELL;
        g.fill(ax + ARROW_W - 4, ay - 2, ax + ARROW_W - 2, ay + 6, head);
        g.fill(ax + ARROW_W - 2, ay, ax + ARROW_W, ay + 4, head);

        Dash.text(g, font, Dash.tr("gui.tc.work.input"), l + 7, t + 21, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.loco.fuel"), l + 7, t + 57, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.work.output"), l + 138, t + 39, Dash.DIM);
    }

    @Override
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        boolean burning = cart.isBurning();
        rows.add(new Row(Dash.tr("gui.tc.work.furnace"), Dash.tr(burning ? "gui.tc.work.lit" : "gui.tc.work.out"),
                -1.0, 0, burning ? Dash.ORANGE : Dash.DIM));
        rows.add(new Row(Dash.tr("gui.tc.work.fuel_left"), Math.round(cart.burnRemaining(100)) + "%",
                burning ? cart.burnRemaining(1000) / 1000.0 : 0.0, Dash.ORANGE));
        rows.add(new Row(Dash.tr("gui.tc.work.progress"), cart.cookProgress(100) + "%", cart.cookProgress(1000) / 1000.0, Dash.AMBER));
        rows.add(massRow());
        return rows;
    }
}
