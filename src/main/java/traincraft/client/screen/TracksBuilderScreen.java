package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import traincraft.vehicle.entity.TracksBuilderEntity;
import traincraft.vehicle.inventory.TracksBuilderMenu;

/**
 * The tracks builder: the cross-section it digs and fills on the left, with its fuel and controls
 * beneath, and what it builds with and what it has dug out on the right.
 */
public class TracksBuilderScreen extends FreightScreen<TracksBuilderMenu> {

    private static final int PROFILE_SHADE = 0x90202428;
    private static final int BUTTONS_Y = 166;

    private final TracksBuilderEntity builder;

    public TracksBuilderScreen(TracksBuilderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 330, 246);
        this.builder = menu.builder();
    }

    @Override
    protected int titleWidth() {
        return TracksBuilderMenu.STORAGE_X - 16;
    }

    @Override
    protected String stockNoun() {
        return "builder";
    }

    @Override
    protected long extraState() {
        return (builder.isStarted() ? 1L : 0L) | (builder.isChunkLoading() ? 2L : 0L);
    }

    @Override
    protected void addContentWidgets() {
        int x = leftPos + 8;
        int y = topPos + BUTTONS_Y;
        addRenderableWidget(new PanelButton(x, y, 46, 16, Component.translatable("gui.tc.builder.start"),
                builder.isStarted() ? Dash.GREEN : Dash.LAMP_OFF, () -> click(TracksBuilderMenu.BUTTON_START)));
        addRenderableWidget(new PanelButton(x + 48, y, 46, 16, Component.translatable("gui.tc.builder.stop"),
                () -> click(TracksBuilderMenu.BUTTON_STOP)));
        addRenderableWidget(new PanelButton(x + 96, y, 48, 16, Component.translatable("gui.tc.builder.reverse"),
                () -> click(TracksBuilderMenu.BUTTON_REVERSE)));
        addRenderableWidget(new PanelButton(x, y + 20, 46, 16, Component.translatable("gui.tc.builder.up"),
                () -> click(TracksBuilderMenu.BUTTON_UP)));
        addRenderableWidget(new PanelButton(x + 48, y + 20, 46, 16, Component.translatable("gui.tc.builder.down"),
                () -> click(TracksBuilderMenu.BUTTON_DOWN)));

        PanelButton chunks = new PanelButton(x + 96, y + 20, 48, 16, Component.translatable("gui.tc.builder.chunks"),
                builder.isChunkLoading() ? Dash.GREEN : Dash.LAMP_OFF, () -> click(TracksBuilderMenu.BUTTON_CHUNK_LOADING));
        boolean allowed = traincraft.TraincraftConfig.CHUNK_LOADING.get();
        chunks.active = allowed;
        chunks.setTooltip(Tooltip.create(Component.translatable(allowed ? "gui.tc.builder.chunks.help" : "gui.tc.builder.chunks.disabled")));
        addRenderableWidget(chunks);
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0 && !TracksBuilderEntity.isProfileCell(cell)) {
            click(TracksBuilderMenu.CELL_BUTTONS + cell);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The template cell under the mouse, bottom row first like the entity, or -1. */
    private int cellAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - leftPos - TracksBuilderMenu.TEMPLATE_X) / 18.0);
        int screenRow = (int) Math.floor((mouseY - topPos - TracksBuilderMenu.TEMPLATE_Y) / 18.0);
        if (column < 0 || column >= TracksBuilderEntity.TEMPLATE_WIDTH || screenRow < 0 || screenRow >= TracksBuilderEntity.TEMPLATE_HEIGHT) {
            return -1;
        }
        return (TracksBuilderEntity.TEMPLATE_HEIGHT - 1 - screenRow) * TracksBuilderEntity.TEMPLATE_WIDTH + column;
    }

    @Override
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        Dash.text(g, font, Dash.tr("gui.tc.builder.materials"), l + TracksBuilderMenu.STORAGE_X, t + 7, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.builder.excavated"), l + TracksBuilderMenu.STORAGE_X, t + TracksBuilderMenu.DUG_Y - 11, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.loco.fuel"), l + TracksBuilderMenu.FUEL_X, t + TracksBuilderMenu.FUEL_Y - 10, Dash.DIM);

        // the fuel gauge, beside its slot
        int gx = l + TracksBuilderMenu.FUEL_X + 21;
        int gy = t + TracksBuilderMenu.FUEL_Y;
        g.fill(gx - 1, gy - 1, gx + 7, gy + 19, Dash.WELL);
        Dash.outline(g, gx - 1, gy - 1, 8, 20, Dash.EDGE);
        int level = Math.min(18, builder.getFuel() * 18 / TracksBuilderEntity.MAX_FUEL);
        if (level > 0) g.fill(gx, gy + 18 - level, gx + 6, gy + 18, Dash.ORANGE);

        // the template: the cross-section, bottom row first
        for (int cell = 0; cell < TracksBuilderEntity.TEMPLATE_CELLS; cell++) {
            int x = l + TracksBuilderMenu.TEMPLATE_X + 1 + cell % TracksBuilderEntity.TEMPLATE_WIDTH * 18;
            int y = t + TracksBuilderMenu.TEMPLATE_Y + 1 + (TracksBuilderEntity.TEMPLATE_HEIGHT - 1 - cell / TracksBuilderEntity.TEMPLATE_WIDTH) * 18;
            Dash.slot(g, x, y);
            if (TracksBuilderEntity.isProfileCell(cell)) {
                if (cell == TracksBuilderEntity.RAIL_CELL) {
                    g.renderItem(new ItemStack(Items.RAIL), x, y);
                }
                g.fill(x - 1, y - 1, x + 17, y + 17, 200, PROFILE_SHADE);
                continue;
            }
            Block block = builder.templateBlock(cell);
            if (block != null) {
                g.renderItem(new ItemStack(block), x, y);
            }
        }

        int hintY = t + BUTTONS_Y + 42;
        for (FormattedCharSequence line : font.split(Component.translatable("gui.tc.builder.hint"), 144)) {
            g.drawString(font, line, l + 8, hintY, Dash.DIM, false);
            hintY += 10;
        }
    }

    @Override
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        TracksBuilderEntity.Status status = builder.status();
        int colour = switch (status) {
            case WORKING -> Dash.GREEN;
            case STOPPED -> Dash.DIM;
            default -> Dash.RED;
        };
        String detail = builder.statusText().substring(status.label.length());
        rows.add(new Row(Dash.tr("gui.tc.builder.status"), Dash.tr("gui.tc.builder.status." + status.name().toLowerCase(), detail), -1.0, 0, colour));
        rows.add(new Row(Dash.tr("gui.tc.builder.height"), builder.railPosition().getY() + " → " + builder.getPlannedHeight()));
        double fuel = (double) builder.getFuel() / TracksBuilderEntity.MAX_FUEL;
        rows.add(new Row(Dash.tr("gui.tc.loco.fuel"), Math.round(fuel * 100) + "%", fuel, Dash.ORANGE, fuel <= 0 ? Dash.RED : Dash.TEXT));
        rows.add(massRow());
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        String detail = builder.statusText();
        if (inside(mouseX, mouseY, contentWidth, 4, SIDE, 40) && !detail.isEmpty()) {
            graphics.renderTooltip(font, Component.literal(detail), mouseX, mouseY);
        }
    }
}
