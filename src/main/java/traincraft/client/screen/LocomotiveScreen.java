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
import traincraft.network.LocomotiveActionPayload;
import traincraft.vehicle.entity.DieselLocomotiveEntity;
import traincraft.vehicle.entity.ElectricLocomotiveEntity;
import traincraft.vehicle.entity.LocomotiveEntity;
import traincraft.vehicle.entity.SteamLocomotiveEntity;
import traincraft.vehicle.inventory.LocomotiveMenu;
import traincraft.vehicle.simulation.HeatState;

/**
 * The locomotive's control desk: speed and the autopilot on the left, what it runs on on the right,
 * its switches in a row beneath, then the inventories.
 */
public class LocomotiveScreen extends AbstractContainerScreen<LocomotiveMenu> {

    // Card positions, relative to the panel's corner. The slots inside them are the menu's.
    private static final int SPEED_X = 6, SPEED_Y = 20, SPEED_W = 132, SPEED_H = 44;
    private static final int AUTO_X = 6, AUTO_Y = 68, AUTO_W = 132, AUTO_H = 40;
    private static final int POWER_X = 142, POWER_Y = 20, POWER_W = 132, POWER_H = 88;
    private static final int SWITCHES_Y = 112, SWITCH_W = 65, SWITCH_H = 14;
    private static final int COUPLING_Y = 130, COUPLING_W = 84;
    private static final int DIVIDER_Y = 146;

    private final LocomotiveEntity loco;

    /** What the buttons were built from, so a change coming back from the server rebuilds them. */
    private long built;

    public LocomotiveScreen(LocomotiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.loco = menu.loco();
        this.imageWidth = LocomotiveMenu.WIDTH;
        this.imageHeight = LocomotiveMenu.HEIGHT;
    }

    private boolean riding() {
        return minecraft != null && minecraft.player != null && minecraft.player.getVehicle() == loco;
    }

    private long state() {
        return (loco.isEngineOn() ? 1L : 0L)
                | (loco.isParkingBrakeOn() ? 2L : 0L)
                | (loco.lightsOn() ? 4L : 0L)
                | (loco.isLocked() ? 8L : 0L)
                | (loco.canBePulled() ? 16L : 0L)
                | (loco.cruising() ? 32L : 0L)
                | (riding() ? 64L : 0L)
                | CouplingButtons.state(loco) << 7;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        built = state();
        boolean riding = riding();

        int x = leftPos + 6;
        int y = topPos + SWITCHES_Y;
        int step = SWITCH_W + 2;
        if (loco instanceof SteamLocomotiveEntity) {
            PanelButton horn = button(x, y, "gui.tc.loco.horn", PanelButton.NO_LAMP, LocomotiveActionPayload.ACTION_HORN);
            horn.active = riding;
            addRenderableWidget(horn);
        } else {
            addRenderableWidget(button(x, y, "gui.tc.loco.engine", lamp(loco.isEngineOn(), Dash.GREEN), LocomotiveActionPayload.ACTION_ENGINE));
        }
        addRenderableWidget(button(x + step, y, "gui.tc.loco.brake", lamp(loco.isParkingBrakeOn(), Dash.RED), LocomotiveActionPayload.ACTION_PARKING_BRAKE));
        addRenderableWidget(button(x + step * 2, y, "gui.tc.loco.lights", lamp(loco.lightsOn(), Dash.AMBER), LocomotiveActionPayload.ACTION_LIGHTS));
        PanelButton lock = button(x + step * 3, y, "gui.tc.loco.lock", lamp(loco.isLocked(), Dash.AMBER), LocomotiveActionPayload.ACTION_LOCK);
        lock.setTooltip(Tooltip.create(Component.translatable("gui.tc.loco.lock_help")
                .append("\n")
                .append(Component.translatable("gui.tc.loco.owner", loco.getOwner().trim().isEmpty() ? "-" : loco.getOwner().trim()))));
        addRenderableWidget(lock);
        PanelButton pull = button(leftPos + imageWidth - 6 - SWITCH_W, topPos + COUPLING_Y - 1, loco.canBePulled() ? "gui.tc.loco.pulled" : "gui.tc.loco.leads", PanelButton.NO_LAMP, LocomotiveActionPayload.ACTION_PULL_MODE);
        pull.setTooltip(Tooltip.create(Component.translatable("gui.tc.loco.pull_help")));
        addRenderableWidget(pull);

        // the autopilot: target down, target up, on and off
        int ay = topPos + AUTO_Y + 16;
        PanelButton down = new PanelButton(leftPos + AUTO_X + 6, ay, 18, 14, Component.literal("-"), () -> send(LocomotiveActionPayload.ACTION_CRUISE_DOWN));
        PanelButton up = new PanelButton(leftPos + AUTO_X + 64, ay, 18, 14, Component.literal("+"), () -> send(LocomotiveActionPayload.ACTION_CRUISE_UP));
        down.active = up.active = riding && loco.cruising();
        PanelButton toggle = new PanelButton(
                leftPos + AUTO_X + 86, ay, 40, 14,
                Component.translatable(loco.cruising() ? "gui.tc.loco.cruise_on" : "gui.tc.loco.cruise_off"),
                lamp(loco.cruising(), Dash.GREEN),
                () -> send(LocomotiveActionPayload.ACTION_CRUISE));
        toggle.active = riding;
        toggle.setTooltip(Tooltip.create(Component.translatable("gui.tc.loco.cruise_help")));
        addRenderableWidget(down);
        addRenderableWidget(up);
        addRenderableWidget(toggle);

        CouplingButtons.add(
                loco,
                font,
                minecraft.level,
                leftPos + 6,
                topPos + COUPLING_Y,
                COUPLING_W,
                true,
                (bx, by, bw, bh, label, onPress) -> new PanelButton(bx, by, bw, bh, label, onPress),
                this::addRenderableWidget);
    }

    private PanelButton button(int x, int y, String key, int lamp, int action) {
        return new PanelButton(x, y, SWITCH_W, SWITCH_H, Component.translatable(key), lamp, () -> send(action));
    }

    private static int lamp(boolean on, int colour) {
        return on ? colour : Dash.LAMP_OFF;
    }

    private void send(int action) {
        PacketDistributor.sendToServer(new LocomotiveActionPayload(loco.getId(), action));
    }

    /**
     * Rebuilds the buttons when the locomotive's state changes, and not before: straight after a press
     * the client still has the old state, and a label rebuilt then would go on saying the old thing.
     */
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
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int l = leftPos;
        int t = topPos;
        Dash.panel(g, l, t, imageWidth, imageHeight);

        Dash.text(g, font, loco.getDisplayName().getString(), l + 8, t + 7, Dash.TEXT);
        Dash.textRight(g, font, consistLine(), l + imageWidth - 8, t + 7, loco.overloaded() ? Dash.RED : Dash.DIM);

        renderSpeed(g, l + SPEED_X, t + SPEED_Y);
        renderAutopilot(g, l + AUTO_X, t + AUTO_Y);
        renderPower(g, l + POWER_X, t + POWER_Y);

        g.fill(l + 6, t + DIVIDER_Y, l + imageWidth - 6, t + DIVIDER_Y + 1, Dash.EDGE);
        Dash.text(g, font, Dash.tr("gui.tc.loco.inventory"), l + LocomotiveMenu.INVENTORY_X, t + DIVIDER_Y + 3, Dash.DIM);
        Dash.text(g, font, Dash.tr("gui.tc.loco.cargo"), l + LocomotiveMenu.CARGO_X, t + DIVIDER_Y + 3, Dash.DIM);
        for (Slot slot : menu.slots) {
            Dash.slot(g, l + slot.x, t + slot.y);
        }
    }

    private void renderSpeed(GuiGraphics g, int x, int y) {
        Dash.card(g, x, y, SPEED_W, SPEED_H);
        int speed = Math.abs(loco.getSpeedKmH());
        float top = loco.getMaxSpeedGauge();
        float reachable = Math.max(0.0F, top - loco.getSpeedSlowDown());
        Dash.text(g, font, Dash.tr("gui.tc.loco.speed").toUpperCase(), x + 6, y + 4, Dash.DIM);

        String figure = Integer.toString(speed);
        Dash.big(g, font, figure, x + 6, y + 15, Dash.TEXT);
        Dash.text(g, font, Dash.tr("gui.tc.loco.kmh"), x + 9 + font.width(figure) * 2, y + 22, Dash.DIM);
        if (loco.cruising()) {
            Dash.textRight(g, font, Dash.tr("gui.tc.hud.auto", loco.cruiseTarget()), x + SPEED_W - 6, y + 4, Dash.AMBER);
        }
        Dash.textRight(g, font, Dash.tr("gui.tc.hud.max", Math.round(reachable)), x + SPEED_W - 6, y + 22, Dash.DIM);

        int bx = x + 6, by = y + 35, bw = SPEED_W - 12;
        double scale = Math.max(1.0F, top);
        Dash.bar(g, bx, by, bw, 4, speed / scale, speed > reachable + 1 ? Dash.AMBER : Dash.GREEN);
        if (reachable < top - 1) Dash.marker(g, bx, by, bw, 4, reachable / scale, Dash.DIM);
        if (loco.cruising()) Dash.marker(g, bx, by, bw, 4, loco.cruiseTarget() / scale, Dash.AMBER);
    }

    private void renderAutopilot(GuiGraphics g, int x, int y) {
        Dash.card(g, x, y, AUTO_W, AUTO_H);
        Dash.text(g, font, Dash.tr("gui.tc.loco.cruise").toUpperCase(), x + 6, y + 4, Dash.DIM);
        String key = traincraft.client.KeyBindings.CRUISE.getTranslatedKeyMessage().getString();
        Dash.textRight(g, font, "[" + key + "]", x + AUTO_W - 6, y + 4, Dash.DIM);
        String target = loco.cruising() ? Integer.toString(loco.cruiseTarget()) : "--";
        Dash.textCentred(g, font, target, x + 44, y + 19, loco.cruising() ? Dash.AMBER : Dash.DIM);
        String hint = !riding() ? "gui.tc.loco.cruise_cab" : loco.cruising() ? "gui.tc.loco.cruise_keys" : "gui.tc.loco.cruise_hold";
        Dash.text(g, font, Dash.tr(hint), x + 6, y + 31, Dash.DIM);
    }

    /** One line of the power card: a label, its figure, and a gauge when it has one. */
    private record Row(String label, String value, double fraction, int colour, int valueColour) {
        Row(String label, String value, double fraction, int colour) {
            this(label, value, fraction, colour, Dash.TEXT);
        }
    }

    private void renderPower(GuiGraphics g, int x, int y) {
        Dash.card(g, x, y, POWER_W, POWER_H);
        List<Row> rows = new ArrayList<>();
        String slotLabel;
        if (loco instanceof ElectricLocomotiveEntity electric) {
            long power = electric.getPower();
            long max = Math.max(1L, electric.getMaxPower());
            rows.add(new Row(
                    Dash.tr("gui.tc.loco.energy") + " " + Math.round(power * 100.0 / max) + "%",
                    he(power) + " / " + he(max),
                    (double) power / max,
                    Dash.BLUE));
            rows.add(new Row(Dash.tr("gui.tc.loco.draw"), he(electric.drawPerTick()) + " HE/t", -1, 0));
            boolean wire = electric.underWire();
            rows.add(new Row(Dash.tr("gui.tc.loco.wire"), Dash.tr(wire ? "gui.tc.loco.wire_yes" : "gui.tc.loco.wire_no"), -1, 0, wire ? Dash.GREEN : Dash.DIM));
            slotLabel = "gui.tc.loco.battery";
        } else if (loco instanceof DieselLocomotiveEntity diesel) {
            int capacity = Math.max(1, diesel.getTankCapacity());
            String name = diesel.getFuel() > 0 ? diesel.getFluidName() : Dash.tr("gui.tc.loco.fuel");
            rows.add(new Row(name, diesel.getFuel() + "/" + capacity + " mB", (double) diesel.getFuel() / capacity, Dash.AMBER));
            if (loco.canOverheat()) rows.add(heatRow());
            rows.add(new Row(Dash.tr("gui.tc.loco.consumption"), consumption() + " mB/s", -1, 0));
            slotLabel = "gui.tc.loco.canister";
        } else {
            rows.add(new Row(Dash.tr("gui.tc.loco.firebox"), percent(loco.getFuelScaled(100)), loco.getFuelScaled(1000) / 1000.0, Dash.ORANGE));
            if (loco instanceof SteamLocomotiveEntity steam) {
                int capacity = Math.max(1, steam.getTankCapacity());
                boolean dry = steam.getWater() <= 1 && steam.isFuelled();
                rows.add(new Row(Dash.tr("gui.tc.loco.water"), dry ? Dash.tr("gui.tc.loco.no_water") : steam.getWater() + "/" + capacity + " mB",
                        (double) steam.getWater() / capacity, Dash.BLUE, dry ? Dash.RED : Dash.TEXT));
            }
            if (loco.canOverheat()) rows.add(heatRow());
            slotLabel = loco instanceof SteamLocomotiveEntity ? "gui.tc.loco.coal_water" : "gui.tc.loco.fuel";
        }

        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int ry = y + 4 + i * 20;
            int room = POWER_W - 16 - font.width(row.value());
            Dash.text(g, font, font.plainSubstrByWidth(row.label(), room), x + 6, ry, Dash.DIM);
            Dash.textRight(g, font, row.value(), x + POWER_W - 6, ry, row.valueColour());
            if (row.fraction() >= 0) Dash.bar(g, x + 6, ry + 10, POWER_W - 12, 4, row.fraction(), row.colour());
        }
        int labelX = loco instanceof SteamLocomotiveEntity ? LocomotiveMenu.WATER_X + 22 : LocomotiveMenu.FUEL_X + 22;
        Dash.text(g, font, Dash.tr(slotLabel), leftPos + labelX, topPos + LocomotiveMenu.FUEL_Y + 4, Dash.DIM);
    }

    private Row heatRow() {
        int full = loco.getOverheatTime() + 30;
        HeatState state = loco.getState();
        int colour = switch (state) {
            case COLD -> Dash.BLUE;
            case WARM, HOT -> Dash.GREEN;
            case VERY_HOT -> Dash.AMBER;
            case TOO_HOT, BROKEN -> Dash.RED;
        };
        return new Row(Dash.tr("gui.tc.loco.boiler"), Dash.tr("gui.tc.loco.state." + state.name().toLowerCase()),
                (double) Math.min(loco.getOverheatLevel(), full) / full, colour, colour);
    }

    private String consumption() {
        String rate = Double.toString(loco.getFuelConsumption() * 0.2);
        return rate.substring(0, Math.min(rate.length(), 4));
    }

    private static String percent(int value) {
        return Math.clamp(value, 0, 100) + "%";
    }

    private static String he(long value) {
        return com.hbm.util.BobMathUtil.getShortNumber(value);
    }

    private String consistLine() {
        String power = Dash.tr("gui.tc.loco.power", loco.currentHorsePower());
        int capacity = Math.round(loco.maxPull());
        if (loco.getCartsPulled() <= 0) {
            String reach = capacity > 0 ? "  ·  " + Dash.tr("gui.tc.loco.capacity", capacity) : "";
            return Dash.tr("gui.tc.loco.no_consist") + reach + "  ·  " + power;
        }
        String mass = capacity > 0 ? Math.round(loco.getMassPulled()) + "/" + capacity : Integer.toString(Math.round(loco.getMassPulled()));
        String line = Dash.tr("gui.tc.loco.consist", loco.getCartsPulled(), mass) + "  ·  " + power;
        return loco.overloaded() ? Dash.tr("gui.tc.loco.overload") + "  ·  " + line : line;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTooltip(graphics, mouseX, mouseY);
        if (inside(mouseX, mouseY, SPEED_X, SPEED_Y, SPEED_W, SPEED_H)
                || inside(mouseX, mouseY, imageWidth - 8 - font.width(consistLine()), 4, font.width(consistLine()), 12)) {
            graphics.renderComponentTooltip(font, details(), mouseX, mouseY);
        }
    }

    /** What the speed card leaves out: how much the train behind costs it. */
    private List<Component> details() {
        return List.of(
                Component.translatable("gui.tc.loco.detail.top", Math.round(loco.getMaxSpeedGauge())),
                Component.translatable("gui.tc.loco.detail.capacity", Math.round(loco.maxPull())),
                Component.translatable("gui.tc.loco.detail.slow", Math.round(loco.getSpeedSlowDown())),
                Component.translatable("gui.tc.loco.detail.accel", Math.round(loco.getAccelSlowDown() * 1000.0) / 1000.0),
                Component.translatable("gui.tc.loco.detail.brake", Math.round(loco.getBrakeSlowDown() * 1000.0) / 1000.0));
    }

    private boolean inside(int mouseX, int mouseY, int x, int y, int w, int h) {
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
