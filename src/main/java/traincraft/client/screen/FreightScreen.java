package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import traincraft.network.StockLockPayload;
import traincraft.vehicle.entity.FreightEntity;
import traincraft.vehicle.inventory.FreightMenu;

/**
 * Every wagon's screen, in the locomotive's control-desk style: the wagon's own slots and gauges on
 * the left, laid out where its menu puts them, and a summary column on the right with the lock and
 * the couplings at its foot. Subclasses draw their gauges in {@link #renderContent} and fill the
 * summary from {@link #summary}.
 */
public class FreightScreen<M extends FreightMenu> extends AbstractContainerScreen<M> {

    /** The summary column's width, panel edge included. */
    protected static final int SIDE = 96;
    private static final int BUTTON_W = SIDE - 10;

    /** One entry in the summary column: a label, its figure, and a gauge when it has one. */
    public record Row(String label, String value, double fraction, int colour, int valueColour) {
        public Row(String label, String value) {
            this(label, value, -1.0, 0, Dash.TEXT);
        }

        public Row(String label, String value, double fraction, int colour) {
            this(label, value, fraction, colour, Dash.TEXT);
        }
    }

    protected final FreightEntity freight;
    private final int rows;
    /** The width of the wagon's own part, left of the summary column. */
    protected final int contentWidth;

    private long built;

    public FreightScreen(M menu, Inventory inventory, Component title) {
        this(menu, inventory, title, 222 - 108 + menu.rows() * 18);
    }

    protected FreightScreen(M menu, Inventory inventory, Component title, int height) {
        this(menu, inventory, title, 176, height);
    }

    protected FreightScreen(M menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title);
        this.contentWidth = width;
        imageWidth = width + SIDE;
        // room for the summary column and its buttons, however few rows the wagon has
        imageHeight = Math.max(height, 150);
        this.freight = menu.freight();
        this.rows = menu.rows();
    }

    /** Kept for the subclasses that still name themselves; the lock's help is translated now. */
    protected String stockNoun() {
        return "freight";
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        built = state();

        int x = leftPos + contentWidth + 2;
        int bottom = topPos + imageHeight - 6;
        PanelButton lock = new PanelButton(
                x, bottom - 14, BUTTON_W, 14,
                Component.translatable("gui.tc.loco.lock"),
                freight.isLocked() ? Dash.AMBER : Dash.LAMP_OFF,
                this::toggleLock);
        String owner = freight.getOwner().trim();
        lock.setTooltip(Tooltip.create(Component.translatable("gui.tc.stock.lock_help")
                .append("\n")
                .append(Component.translatable("gui.tc.loco.owner", owner.isEmpty() ? "-" : owner))));
        addRenderableWidget(lock);
        CouplingButtons.add(
                freight,
                font,
                minecraft.level,
                x,
                bottom - 14 - 2 - CouplingButtons.HEIGHT,
                BUTTON_W,
                false,
                (bx, by, bw, bh, label, onPress) -> new PanelButton(bx, by, bw, bh, label, onPress),
                this::addRenderableWidget);
        addContentWidgets();
    }

    /** How much room the name has before it would run into the wagon's own labels. */
    protected int titleWidth() {
        return contentWidth - 16;
    }

    /** The wagon's own buttons, if it has any. */
    protected void addContentWidgets() {}

    /**
     * Whether the panel draws this slot's frame. A screen that puts the wagon's slots over its own artwork, which
     * already has the frames in it, says no.
     */
    protected boolean drawsSlotFrame(Slot slot) {
        return true;
    }

    /** Whatever else, when it changes, should rebuild the buttons. */
    protected long extraState() {
        return 0L;
    }

    private long state() {
        return (freight.isLocked() ? 1L : 0L) | CouplingButtons.state(freight) << 1 ^ extraState() * 31L;
    }

    private void toggleLock() {
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        if (!minecraft.player.getGameProfile().getName().equalsIgnoreCase(freight.getOwner())) {
            minecraft.player.sendSystemMessage(Component.translatable("gui.tc.stock.not_owner"));
            return;
        }
        PacketDistributor.sendToServer(new StockLockPayload(freight.getId(), !freight.isLocked()));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (built != state()) {
            rebuildWidgets();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // drawn with the panel, in renderBg
    }

    @Override
    protected final void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int l = leftPos;
        int t = topPos;
        Dash.panel(g, l, t, imageWidth, imageHeight);
        Dash.text(g, font, font.plainSubstrByWidth(freight.getDisplayName().getString(), titleWidth()), l + 8, t + 6, Dash.TEXT);

        for (Slot slot : menu.slots) {
            if (drawsSlotFrame(slot)) {
                Dash.slot(g, l + slot.x, t + slot.y);
            }
        }
        int inventoryTop = Integer.MAX_VALUE;
        int inventoryLeft = 8;
        for (Slot slot : menu.slots) {
            if (slot.container instanceof Inventory && slot.y < inventoryTop) {
                inventoryTop = slot.y;
                inventoryLeft = slot.x;
            }
        }
        if (inventoryTop != Integer.MAX_VALUE) {
            for (Slot slot : menu.slots) {
                if (slot.container instanceof Inventory && slot.y == inventoryTop) inventoryLeft = Math.min(inventoryLeft, slot.x);
            }
            Dash.text(g, font, Dash.tr("gui.tc.loco.inventory"), l + inventoryLeft - 1, t + inventoryTop - 11, Dash.DIM);
        }

        renderContent(g, l, t, mouseX, mouseY);
        renderSummary(g, l + contentWidth, t + 4);
    }

    /** The wagon's own gauges and labels; {@code l, t} are the panel's corner. */
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        int top = Integer.MAX_VALUE;
        int left = 8;
        for (Slot slot : menu.slots) {
            if (slot.container == freight && slot.y < top) {
                top = slot.y;
                left = slot.x;
            }
        }
        // a grid right under the title needs no label of its own: the wagon's name is its heading
        if (top != Integer.MAX_VALUE && top >= 30) {
            Dash.text(g, font, Dash.tr("gui.tc.stock.cargo"), l + left - 1, t + top - 11, Dash.DIM);
        }
    }

    private void renderSummary(GuiGraphics g, int x, int y) {
        int w = SIDE - 6;
        int h = imageHeight - 8;
        Dash.card(g, x, y, w, h);
        Dash.text(g, font, Dash.tr("gui.tc.stock.summary").toUpperCase(), x + 5, y + 4, Dash.DIM);
        int ry = y + 17;
        for (Row row : summary()) {
            Dash.text(g, font, font.plainSubstrByWidth(row.label(), w - 10), x + 5, ry, Dash.DIM);
            Dash.text(g, font, font.plainSubstrByWidth(row.value(), w - 10), x + 5, ry + 9, row.valueColour());
            ry += 19;
            if (row.fraction() >= 0.0) {
                Dash.bar(g, x + 5, ry - 1, w - 10, 3, row.fraction(), row.colour());
                ry += 5;
            }
            ry += 2;
        }
    }

    /** What the summary column says. A plain wagon: how full it is and what it weighs. */
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        int used = 0;
        int total = 0;
        int items = 0;
        for (Slot slot : menu.slots) {
            if (slot.container != freight) continue;
            total++;
            if (slot.hasItem()) {
                used++;
                items += slot.getItem().getCount();
            }
        }
        rows.add(new Row(Dash.tr("gui.tc.stock.cargo"), Dash.tr("gui.tc.stock.slots", used, total),
                total == 0 ? 0.0 : (double) used / total, used == total && total > 0 ? Dash.AMBER : Dash.GREEN));
        rows.add(new Row(Dash.tr("gui.tc.stock.items"), Integer.toString(items)));
        rows.add(massRow());
        return rows;
    }

    protected Row massRow() {
        return new Row(Dash.tr("gui.tc.stock.mass"), Dash.tr("gui.tc.stock.tons", Math.round(freight.weightKg())));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTooltip(graphics, mouseX, mouseY);
    }

    protected boolean inside(int mouseX, int mouseY, int x, int y, int w, int h) {
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
