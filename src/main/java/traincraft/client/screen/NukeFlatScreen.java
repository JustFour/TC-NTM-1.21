package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import traincraft.vehicle.entity.NukeFlatFreightEntity;
import traincraft.vehicle.inventory.NukeFlatMenu;

/**
 * The special flat's screen: the Gadget block's own schematic on the left, with its six part slots where the block
 * puts them and the Gadget itself in a slot of its own beside the bomb, and the firing desk in a column of its own
 * between the schematic and the summary -- the timer's display, its four setting buttons, and the firing button,
 * which asks once more before it starts the countdown. While the countdown runs the button stops it instead.
 */
public class NukeFlatScreen extends FreightScreen<NukeFlatMenu> {

    /** NTM's own schematic, drawn as the block's screen draws it. */
    private static final ResourceLocation SCHEMATIC =
            ResourceLocation.fromNamespaceAndPath("hbm", "textures/gui/weapon/gadgetschematic.png");
    /** The band under the title the schematic is drawn in, and the part of it the block's panel fills. */
    private static final int SCHEMATIC_Y = 16, SCHEMATIC_W = 176, SCHEMATIC_H = 76;

    /** The desk, right of the schematic. */
    private static final int DESK_X = SCHEMATIC_W + 2, DESK_W = 64;
    private static final int DISPLAY_Y = 56, DISPLAY_H = 16, STEPS_Y = 76, FIRE_Y = 90;
    private static final long CONFIRM_MS = 3000;

    private static final String[] SLOT_HINTS = {
        "gui.tc.nuke.slot.gadget", "gui.tc.nuke.slot.wiring", "gui.tc.nuke.slot.lens", "gui.tc.nuke.slot.lens",
        "gui.tc.nuke.slot.lens", "gui.tc.nuke.slot.lens", "gui.tc.nuke.slot.core",
    };
    private static final String[] SLOT_FALLBACKS = {
        "The Gadget itself", "Gadget wiring", "Early explosive lenses", "Early explosive lenses",
        "Early explosive lenses", "Early explosive lenses", "Gadget core",
    };

    private final NukeFlatFreightEntity wagon;
    private long confirmUntil;

    public NukeFlatScreen(NukeFlatMenu menu, Inventory inventory, Component title) {
        // the schematic, the desk beside it, and the summary column the base class adds
        super(menu, inventory, title, DESK_X + DESK_W + 4, 180);
        this.wagon = menu.wagon();
    }

    @Override
    protected int titleWidth() {
        return SCHEMATIC_W - 12;
    }

    @Override
    protected boolean drawsSlotFrame(Slot slot) {
        // the schematic has the part frames drawn in it already; the Gadget's own slot sits on plain plate
        return slot.container != wagon || slot.getContainerSlot() == NukeFlatFreightEntity.GADGET;
    }

    private boolean confirming() {
        return System.currentTimeMillis() < confirmUntil;
    }

    @Override
    protected long extraState() {
        return (wagon.countdown() >= 0 ? 1L : 0L) | (wagon.isComplete() ? 2L : 0L) | (confirming() ? 4L : 0L)
                | (wagon.gadgetInstalled() ? 8L : 0L);
    }

    private void press(int button) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        }
    }

    @Override
    protected void addContentWidgets() {
        boolean running = wagon.countdown() >= 0;
        int[][] steps = {
            {NukeFlatFreightEntity.BUTTON_MINUS_10, -10}, {NukeFlatFreightEntity.BUTTON_MINUS_1, -1},
            {NukeFlatFreightEntity.BUTTON_PLUS_1, 1}, {NukeFlatFreightEntity.BUTTON_PLUS_10, 10},
        };
        for (int i = 0; i < steps.length; i++) {
            int button = steps[i][0];
            String label = (steps[i][1] > 0 ? "+" : "") + steps[i][1];
            PanelButton step = new PanelButton(leftPos + DESK_X + i * 17, topPos + STEPS_Y, 15, 12,
                    Component.literal(label), () -> press(button));
            step.active = !running;
            addRenderableWidget(step);
        }
        PanelButton fire;
        if (running) {
            fire = new PanelButton(leftPos + DESK_X, topPos + FIRE_Y, DESK_W, 14,
                    Component.translatableWithFallback("gui.tc.nuke.abort", "Abort"), Dash.GREEN,
                    () -> press(NukeFlatFreightEntity.BUTTON_ABORT));
        } else if (confirming()) {
            fire = new PanelButton(leftPos + DESK_X, topPos + FIRE_Y, DESK_W, 14,
                    Component.translatableWithFallback("gui.tc.nuke.confirm", "Confirm!"), Dash.RED,
                    () -> {
                        confirmUntil = 0;
                        press(NukeFlatFreightEntity.BUTTON_START);
                    });
        } else {
            fire = new PanelButton(leftPos + DESK_X, topPos + FIRE_Y, DESK_W, 14,
                    Component.translatableWithFallback("gui.tc.nuke.fire", "Detonate"),
                    wagon.isComplete() ? Dash.AMBER : Dash.LAMP_OFF,
                    () -> confirmUntil = System.currentTimeMillis() + CONFIRM_MS);
            fire.active = wagon.isComplete();
            fire.setTooltip(Tooltip.create(wagon.isComplete()
                    ? Component.translatableWithFallback("gui.tc.nuke.fire_help",
                            "Starts the countdown; press again to confirm. At 0:00 the bomb goes off at once.")
                    : Component.translatableWithFallback("tc.nuke.incomplete", "The bomb is not assembled")));
        }
        addRenderableWidget(fire);
    }

    private static String clock(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    /**
     * The block's screen lights a 24x24 quadrant of the bomb per lens slot, in slot order, and a 16x16 core window
     * once the bomb is whole. All five sprites come from the same schematic texture.
     */
    private static final int[][] LENS_QUADRANTS = {
        {82, 19, 176, 0}, {106, 19, 200, 0}, {82, 43, 176, 24}, {106, 43, 200, 24},
    };
    private static final int WINDOW_X = 134, WINDOW_Y = 35, WINDOW_U = 176, WINDOW_V = 48;

    @Override
    protected void renderContent(GuiGraphics g, int l, int t, int mouseX, int mouseY) {
        // the block's own plate: the bomb, its slots and the schematic's drawing of them
        g.blit(SCHEMATIC, l, t + SCHEMATIC_Y, 0, 0, SCHEMATIC_W, SCHEMATIC_H);

        // a lens in its slot paints its quadrant of the bomb, as the block's screen does
        for (int i = 0; i < LENS_QUADRANTS.length; i++) {
            int slot = NukeFlatFreightEntity.WIRING + 1 + i;
            if (!NukeFlatFreightEntity.fits(slot, wagon.getItem(slot))) {
                continue;
            }
            int[] q = LENS_QUADRANTS[i];
            g.blit(SCHEMATIC, l + q[0], t + SCHEMATIC_Y + q[1], q[2], q[3], 24, 24);
        }
        // and the whole bomb lights the core window
        if (wagon.isComplete()) {
            g.blit(SCHEMATIC, l + WINDOW_X, t + SCHEMATIC_Y + WINDOW_Y, WINDOW_U, WINDOW_V, 16, 16);
        }

        int[] gadget = NukeFlatMenu.SLOT_POSITIONS[NukeFlatFreightEntity.GADGET];
        Dash.text(g, font, Dash.tr("gui.tc.nuke.gadget"), l + gadget[0] + 20, t + gadget[1] + 4,
                wagon.gadgetInstalled() ? Dash.TEXT : Dash.DIM);

        // the firing desk
        int x = l + DESK_X;
        Dash.text(g, font, Dash.tr("gui.tc.nuke.timer"), x - 1, t + DISPLAY_Y - 10, Dash.DIM);
        int y = t + DISPLAY_Y;
        g.fill(x - 1, y - 1, x + DESK_W + 1, y + DISPLAY_H + 1, Dash.EDGE);
        g.fill(x, y, x + DESK_W, y + DISPLAY_H, 0xFF140D0B);
        int running = wagon.countdown();
        int seconds = running >= 0 ? (running + 19) / 20 : wagon.timerSeconds();
        boolean blink = running >= 0 && (System.currentTimeMillis() / 250) % 2 == 0;
        String text = clock(seconds);
        int colour = running >= 0 ? (blink ? 0xFFFF6040 : 0xFFB02010) : 0xFFFF3B24;
        g.pose().pushPose();
        g.pose().translate(x + DESK_W / 2.0F, y + DISPLAY_H / 2.0F - 6.0F, 0.0F);
        g.pose().scale(1.5F, 1.5F, 1.0F);
        g.drawString(font, text, -font.width(text) / 2, 0, colour, false);
        g.pose().popPose();
    }

    @Override
    protected List<Row> summary() {
        List<Row> rows = new ArrayList<>();
        int fitted = 0;
        for (int slot = NukeFlatFreightEntity.WIRING; slot < NukeFlatFreightEntity.SLOTS; slot++) {
            if (NukeFlatFreightEntity.fits(slot, wagon.getItem(slot))) fitted++;
        }
        int parts = NukeFlatFreightEntity.SLOTS - 1;
        rows.add(new Row(Dash.tr("gui.tc.nuke.assembly"), fitted + "/" + parts,
                fitted / (double) parts, fitted == parts ? Dash.RED : Dash.AMBER));
        String state;
        int colour;
        if (wagon.countdown() >= 0) {
            state = Dash.tr("gui.tc.nuke.state.countdown");
            colour = Dash.RED;
        } else if (wagon.isComplete()) {
            state = Dash.tr("gui.tc.nuke.state.ready");
            colour = Dash.ORANGE;
        } else {
            state = Dash.tr("gui.tc.nuke.state.safe");
            colour = Dash.GREEN;
        }
        rows.add(new Row(Dash.tr("gui.tc.nuke.state"), state, -1.0, 0, colour));
        rows.add(massRow());
        return rows;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        Slot hovered = hoveredSlot;
        if (hovered != null && !hovered.hasItem() && hovered.container == wagon
                && hovered.getContainerSlot() < SLOT_HINTS.length) {
            int index = hovered.getContainerSlot();
            graphics.renderTooltip(font, Component.translatableWithFallback(SLOT_HINTS[index], SLOT_FALLBACKS[index]),
                    mouseX, mouseY);
        }
    }
}
