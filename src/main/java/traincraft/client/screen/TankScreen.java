package traincraft.client.screen;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import traincraft.vehicle.entity.TankCartEntity;
import traincraft.vehicle.inventory.TankMenu;

/**
 * The tank car, laid out like an NTM tank: the Fluid Identifier pair top right, containers emptied
 * into the car bottom left, containers filled from it bottom right, and the tank between them.
 */
public class TankScreen extends FreightScreen<TankMenu> {

    private static final int GAUGE_X = 58, GAUGE_Y = 17, GAUGE_W = 64, GAUGE_H = 50;

    private static final String[] SLOT_HINTS = {
        "gui.tc.tank.identifier_in",
        "gui.tc.tank.identifier_out",
        "gui.tc.tank.load_in",
        "gui.tc.tank.load_out",
        "gui.tc.tank.unload_in",
        "gui.tc.tank.unload_out",
    };

    private static final String[] SLOT_FALLBACKS = {
        "Fluid Identifier",
        "Identifier output",
        "Full container: empties into the car",
        "Emptied container",
        "Empty container: filled from the car",
        "Filled container",
    };

    private final TankCartEntity tank;

    public TankScreen(TankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 166);
        this.tank = menu.tank();
    }

    @Override
    protected int titleWidth() {
        return TankMenu.SLOT_POSITIONS[TankCartEntity.IDENTIFIER_IN][0] - 16;
    }

    @Override
    protected String stockNoun() {
        return "tank cart";
    }

    private int fluidColour() {
        return 0xFF000000 | (tank.displayedType().getColor() & 0xFFFFFF);
    }

    private double fraction() {
        int capacity = tank.getTankCapacity();
        return capacity <= 0 ? 0.0 : Math.min(1.0, (double) tank.getAmount() / capacity);
    }

    @Override
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        int x = l + GAUGE_X, y = t + GAUGE_Y;
        g.fill(x - 1, y - 1, x + GAUGE_W + 1, y + GAUGE_H + 1, Dash.WELL);
        Dash.outline(g, x - 1, y - 1, GAUGE_W + 2, GAUGE_H + 2, Dash.EDGE);
        int level = (int) Math.round(fraction() * GAUGE_H);
        if (level > 0) {
            g.fill(x, y + GAUGE_H - level, x + GAUGE_W, y + GAUGE_H, fluidColour());
            g.fill(x, y + GAUGE_H - level, x + GAUGE_W, y + GAUGE_H - level + 1, Dash.lighter(fluidColour()));
        }
        for (int mark = 1; mark < 5; mark++) {
            int my = y + GAUGE_H - mark * GAUGE_H / 5;
            g.fill(x, my, x + 4, my + 1, 0x80FFFFFF);
            g.fill(x + GAUGE_W - 4, my, x + GAUGE_W, my + 1, 0x80FFFFFF);
        }
        String percent = Math.round(fraction() * 100) + "%";
        g.drawString(font, percent, x + GAUGE_W / 2 - font.width(percent) / 2, y + GAUGE_H / 2 - 4, Dash.TEXT, true);

        int[] load = TankMenu.SLOT_POSITIONS[TankCartEntity.LOAD_IN];
        int[] unload = TankMenu.SLOT_POSITIONS[TankCartEntity.UNLOAD_IN];
        int[] id = TankMenu.SLOT_POSITIONS[TankCartEntity.IDENTIFIER_IN];
        Dash.text(g, font, Dash.tr("gui.tc.tank.fill_label"), l + load[0] - 1, t + load[1] - 11, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.tank.drain_label"), l + unload[0] - 1, t + unload[1] - 11, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.tank.type_label"), l + id[0] - 1, t + id[1] - 11, Dash.DIM);
    }

    @Override
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        FluidType type = tank.displayedType();
        boolean empty = type == Fluids.NONE;
        rows.add(new Row(Dash.tr("gui.tc.tank.fluid"),
                empty ? Dash.tr("gui.tc.tank.none") : type.getDisplayName().getString(), -1.0, 0, empty ? Dash.DIM : Dash.TEXT));
        rows.add(new Row(Dash.tr("gui.tc.tank.volume"), tank.getAmount() + "/" + tank.getTankCapacity() + " mB",
                fraction(), empty ? Dash.DIM : fluidColour()));
        int kindColour = switch (tank.kind()) {
            case HAZARDOUS -> Dash.ORANGE;
            case FUEL -> Dash.AMBER;
            case ORDINARY -> Dash.TEXT;
        };
        rows.add(new Row(Dash.tr("gui.tc.tank.accepts"), Dash.tr("gui.tc.tank.kind_short." + tank.kind().name().toLowerCase()), -1.0, 0, kindColour));
        rows.add(massRow());
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        if (inside(mouseX, mouseY, GAUGE_X - 1, GAUGE_Y - 1, GAUGE_W + 2, GAUGE_H + 2)) {
            graphics.renderComponentTooltip(font, gaugeTooltip(), mouseX, mouseY);
            return;
        }
        Slot hovered = hoveredSlot;
        if (hovered != null && !hovered.hasItem() && hovered.container == tank && hovered.getContainerSlot() < SLOT_HINTS.length) {
            int index = hovered.getContainerSlot();
            graphics.renderTooltip(
                    font,
                    Component.translatableWithFallback(SLOT_HINTS[index], SLOT_FALLBACKS[index]),
                    mouseX,
                    mouseY);
        }
    }

    private List<Component> gaugeTooltip() {
        List<Component> lines = new ArrayList<>();
        FluidType type = tank.displayedType();
        String amount = tank.getAmount() + "/" + tank.getTankCapacity() + " mB";
        if (type == Fluids.NONE) {
            lines.add(Component.translatableWithFallback("gui.tc.tank.unset", "No fluid set")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal(amount));
        } else {
            lines.add(type.getDisplayName());
            lines.add(Component.literal(amount));
            type.addInfo(lines);
        }
        switch (tank.kind()) {
            case HAZARDOUS -> lines.add(Component.translatableWithFallback(
                            "gui.tc.tank.kind.hazardous", "Molten and highly corrosive cargo only")
                    .withStyle(ChatFormatting.GOLD));
            case FUEL -> lines.add(Component.translatableWithFallback(
                            "gui.tc.tank.kind.fuel", "Diesel and kerosene only")
                    .withStyle(ChatFormatting.GOLD));
            case ORDINARY -> lines.add(Component.translatableWithFallback(
                            "gui.tc.tank.kind.ordinary", "No molten or highly corrosive cargo")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }
}
