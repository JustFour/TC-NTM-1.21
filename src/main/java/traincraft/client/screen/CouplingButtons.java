package traincraft.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import traincraft.network.CouplingActionPayload;
import traincraft.vehicle.coupling.VehicleEnd;
import traincraft.vehicle.entity.RollingStockEntity;

import java.util.function.Consumer;

/**
 * A piece of stock's coupling controls, as every screen that shows them lays them out.
 *
 * <p>Never more than two buttons, because the toggle that arms the vehicle and the releases are
 * not all wanted at once: a vehicle with both ends coupled has nothing left to arm. Two rows is
 * what the panels have room for above their own strip of buttons.
 *
 * <p>Neither control names an end. Most freight is symmetric, so "front" and "rear" tell a player
 * nothing about which half of the wagon they are looking at; arming takes every free end at once,
 * and a release is named after the vehicle on the other side of it.
 */
public final class CouplingButtons {

    public static final int HEIGHT = 12;

    /** Rows are laid out upwards from the anchor, so the bottom one never moves. */
    private static final int ROW = HEIGHT + 2;

    /** Room the button's own frame takes, before the label has anywhere to go. */
    private static final int PADDING = 8;

    private CouplingButtons() {}

    /** Makes one button; the screens differ in how theirs look. */
    public interface Factory {
        AbstractWidget make(int x, int y, int width, int height, Component label, Runnable onPress);
    }

    private static final Factory VANILLA =
            (x, y, width, height, label, onPress) ->
                    Button.builder(label, button -> onPress.run()).bounds(x, y, width, height).build();

    /** Builds the controls with their bottom row at {@code y}, growing upwards. */
    public static void add(
            RollingStockEntity stock,
            Font font,
            ClientLevel level,
            int x,
            int y,
            int width,
            Consumer<AbstractWidget> sink) {
        add(stock, font, level, x, y, width, false, VANILLA, sink);
    }

    /**
     * As {@link #add(RollingStockEntity, Font, ClientLevel, int, int, int, Consumer)}, with buttons from
     * {@code factory}; {@code across} lays them side by side, rightwards, rather than stacking them up.
     */
    public static void add(
            RollingStockEntity stock,
            Font font,
            ClientLevel level,
            int x,
            int y,
            int width,
            boolean across,
            Factory factory,
            Consumer<AbstractWidget> sink) {
        int row = 0;
        if (stock.coupledId(VehicleEnd.FRONT) == -1 || stock.coupledId(VehicleEnd.BACK) == -1) {
            sink.accept(
                    factory.make(
                            x,
                            y,
                            width,
                            HEIGHT,
                            Component.translatable(stock.isArmed() ? "gui.tc.coupling.armed" : "gui.tc.coupling.disarmed"),
                            () -> send(stock, CouplingActionPayload.ACTION_ARM)));
            row++;
        }
        for (VehicleEnd end : VehicleEnd.values()) {
            if (stock.coupledId(end) == -1) {
                continue;
            }
            int action =
                    end == VehicleEnd.FRONT
                            ? CouplingActionPayload.ACTION_RELEASE_FRONT
                            : CouplingActionPayload.ACTION_RELEASE_BACK;
            sink.accept(
                    factory.make(
                            across ? x + row * (width + 2) : x,
                            across ? y : y - row * ROW,
                            width,
                            HEIGHT,
                            releaseLabel(stock, end, level, font, width),
                            () -> send(stock, action)));
            row++;
        }
    }

    /** What the buttons were built to say, so a change coming back from the server is noticed. */
    public static long state(RollingStockEntity stock) {
        return (stock.isArmed() ? 1L : 0L)
                | (long) (stock.coupledId(VehicleEnd.FRONT) + 1) << 1
                | (long) (stock.coupledId(VehicleEnd.BACK) + 1) << 32;
    }

    /**
     * What a release button says.
     *
     * <p>The neighbour's name on its own is enough until a wagon has the same thing coupled to
     * both ends, which a rake of identical freight does constantly; then the compass bearing the
     * end points along separates them, and opposite ends always bear opposite ways. A label that
     * will not fit falls back to the bearing alone rather than being cut in half.
     */
    private static Component releaseLabel(
            RollingStockEntity stock, VehicleEnd end, ClientLevel level, Font font, int width) {
        String name = neighbourName(stock, end, level);
        VehicleEnd other = end == VehicleEnd.FRONT ? VehicleEnd.BACK : VehicleEnd.FRONT;
        if (!name.isEmpty() && !name.equals(neighbourName(stock, other, level))) {
            Component label = Component.translatable("gui.tc.coupling.release", name);
            if (font.width(label) <= width - PADDING) {
                return label;
            }
        }
        if (name.isEmpty()) {
            return Component.translatable("gui.tc.coupling.release_any");
        }
        return Component.translatable("gui.tc.coupling.release_bearing", bearing(stock, end));
    }

    private static String neighbourName(
            RollingStockEntity stock, VehicleEnd end, ClientLevel level) {
        int id = stock.coupledId(end);
        if (id <= 0) {
            return "";
        }
        var neighbour = level.getEntity(id);
        return neighbour == null ? "" : neighbour.getDisplayName().getString();
    }

    /**
     * Which way the end points.
     *
     * <p>The model's front lies opposite the yaw -- that is the axis the body's parts are laid out
     * along -- so the front end bears the other way round from the heading.
     */
    private static String bearing(RollingStockEntity stock, VehicleEnd end) {
        return Direction.fromYRot(stock.getYRot() + (end == VehicleEnd.FRONT ? 180.0F : 0.0F))
                .getName();
    }

    private static void send(RollingStockEntity stock, int action) {
        PacketDistributor.sendToServer(new CouplingActionPayload(stock.getId(), action));
    }
}
