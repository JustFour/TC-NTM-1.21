package traincraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;
import traincraft.Traincraft;
import traincraft.vehicle.entity.DieselLocomotiveEntity;
import traincraft.vehicle.entity.ElectricLocomotiveEntity;
import traincraft.vehicle.entity.LocomotiveEntity;
import traincraft.vehicle.entity.SteamLocomotiveEntity;
import traincraft.vehicle.simulation.HeatState;

/**
 * The driver's readout, bottom right while riding a locomotive: speed against the top speed and
 * the autopilot's target, the switches that matter on the move, and what it is running on.
 */
public class LocomotiveHud implements LayeredDraw.Layer {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, "loco_hud");

    private static final int WIDTH = 148;
    private static final int MARGIN = 6;
    private static final int ROW = 16;

    private record Gauge(String label, String value, double fraction, int colour, int valueColour) {}

    @Override
    public void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null
                || minecraft.options.hideGui
                || !(minecraft.player.getVehicle() instanceof LocomotiveEntity loco)) {
            return;
        }
        Font font = minecraft.font;
        List<Gauge> gauges = gauges(loco);

        if (loco instanceof SteamLocomotiveEntity steam && steam.getWater() <= 1 && steam.isFuelled()) {
            // a dry boiler with a fire in it is about to blow; the whole screen says so
            g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), 0x30520000, 0x70770000);
        }

        int height = 48 + gauges.size() * ROW;
        int x = g.guiWidth() - WIDTH - MARGIN;
        int y = g.guiHeight() - height - MARGIN;
        Dash.panel(g, x, y, WIDTH, height);

        int speed = Math.abs(loco.getSpeedKmH());
        float top = loco.getMaxSpeedGauge();
        float reachable = Math.max(0.0F, top - loco.getSpeedSlowDown());
        String figure = Integer.toString(speed);
        Dash.big(g, font, figure, x + 6, y + 6, Dash.TEXT);
        Dash.text(g, font, Dash.tr("gui.tc.loco.kmh"), x + 9 + font.width(figure) * 2, y + 13, Dash.DIM);
        if (loco.overloaded()) {
            Dash.textRight(g, font, Dash.tr("gui.tc.hud.overload"), x + WIDTH - 6, y + 5, Dash.RED);
        } else {
            Dash.textRight(g, font, Dash.tr("gui.tc.hud.max", Math.round(reachable)), x + WIDTH - 6, y + 5, Dash.DIM);
        }
        if (loco.cruising()) {
            Dash.textRight(g, font, Dash.tr("gui.tc.hud.auto", loco.cruiseTarget()), x + WIDTH - 6, y + 15, Dash.AMBER);
        }

        int bx = x + 6, by = y + 27, bw = WIDTH - 12;
        double scale = Math.max(1.0F, top);
        Dash.bar(g, bx, by, bw, 4, speed / scale, speed > reachable + 1 ? Dash.AMBER : Dash.GREEN);
        if (reachable < top - 1) Dash.marker(g, bx, by, bw, 4, reachable / scale, Dash.DIM);
        if (loco.cruising()) Dash.marker(g, bx, by, bw, 4, loco.cruiseTarget() / scale, Dash.AMBER);

        int sy = y + 37;
        int third = (WIDTH - 12) / 3;
        if (!(loco instanceof SteamLocomotiveEntity)) {
            status(g, font, x + 6, sy, "gui.tc.hud.engine", loco.isEngineOn(), Dash.GREEN);
        } else {
            status(g, font, x + 6, sy, "gui.tc.hud.auto_short", loco.cruising(), Dash.AMBER);
        }
        status(g, font, x + 6 + third, sy, "gui.tc.hud.brake", loco.isParkingBrakeOn() || loco.isBraking(), Dash.RED);
        status(g, font, x + 6 + third * 2, sy, "gui.tc.hud.lights", loco.lightsOn(), Dash.AMBER);

        for (int i = 0; i < gauges.size(); i++) {
            Gauge gauge = gauges.get(i);
            int gy = y + 48 + i * ROW;
            Dash.text(g, font, font.plainSubstrByWidth(gauge.label(), WIDTH - 16 - font.width(gauge.value())), x + 6, gy, Dash.DIM);
            Dash.textRight(g, font, gauge.value(), x + WIDTH - 6, gy, gauge.valueColour());
            Dash.bar(g, x + 6, gy + 10, WIDTH - 12, 3, gauge.fraction(), gauge.colour());
        }
    }

    private static void status(GuiGraphics g, Font font, int x, int y, String key, boolean on, int colour) {
        Dash.lamp(g, x, y + 2, on ? colour : Dash.LAMP_OFF);
        Dash.text(g, font, Dash.tr(key), x + 7, y, on ? Dash.TEXT : Dash.DIM);
    }

    private static List<Gauge> gauges(LocomotiveEntity loco) {
        List<Gauge> gauges = new ArrayList<>();
        if (loco instanceof ElectricLocomotiveEntity electric) {
            double fraction = (double) electric.getPower() / Math.max(1L, electric.getMaxPower());
            String wire = electric.underWire() ? " · " + Dash.tr("gui.tc.hud.wire") : "";
            gauges.add(new Gauge(Dash.tr("gui.tc.loco.energy") + wire, Math.round(fraction * 100) + "%", fraction, Dash.BLUE, Dash.TEXT));
        } else if (loco instanceof DieselLocomotiveEntity diesel) {
            double fraction = (double) diesel.getFuel() / Math.max(1, diesel.getTankCapacity());
            gauges.add(new Gauge(Dash.tr("gui.tc.loco.fuel"), Math.round(fraction * 100) + "%", fraction, Dash.AMBER, fraction <= 0 ? Dash.RED : Dash.TEXT));
        } else {
            double fraction = loco.getFuelScaled(1000) / 1000.0;
            gauges.add(new Gauge(Dash.tr("gui.tc.loco.firebox"), Math.round(fraction * 100) + "%", fraction, Dash.ORANGE, fraction <= 0 ? Dash.RED : Dash.TEXT));
            if (loco instanceof SteamLocomotiveEntity steam) {
                double water = (double) steam.getWater() / Math.max(1, steam.getTankCapacity());
                boolean dry = steam.getWater() <= 1 && steam.isFuelled();
                gauges.add(new Gauge(Dash.tr("gui.tc.loco.water"), dry ? Dash.tr("gui.tc.loco.no_water") : Math.round(water * 100) + "%",
                        water, Dash.BLUE, dry ? Dash.RED : Dash.TEXT));
            }
        }
        if (loco.canOverheat()) {
            int full = loco.getOverheatTime() + 30;
            HeatState state = loco.getState();
            int colour = switch (state) {
                case COLD -> Dash.BLUE;
                case WARM, HOT -> Dash.GREEN;
                case VERY_HOT -> Dash.AMBER;
                case TOO_HOT, BROKEN -> Dash.RED;
            };
            gauges.add(new Gauge(Dash.tr("gui.tc.loco.boiler"), Dash.tr("gui.tc.loco.state." + state.name().toLowerCase()),
                    (double) Math.min(loco.getOverheatLevel(), full) / full, colour, colour));
        }
        return gauges;
    }
}
