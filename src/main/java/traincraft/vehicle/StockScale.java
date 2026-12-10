package traincraft.vehicle;

import net.minecraft.world.phys.Vec3;

/**
 * One size factor for all rolling stock. Models, bounds, coupling gaps, bogie spacing, seats and
 * smoke all grow together, about the rail head, so wheels stay on the rails.
 */
public final class StockScale {
    /** How much larger than the original Traincraft models stock is drawn and simulated. */
    public static final double SCALE = 1.12;

    /** Height of the rail head below the stock's position, the fixed point of the scaling. */
    public static final double RAIL = -0.75;

    private StockScale() {}

    /** A length along or across the stock. */
    public static double len(double value) {
        return value * SCALE;
    }

    /** A height relative to the stock's position. */
    public static double up(double y) {
        return RAIL + (y - RAIL) * SCALE;
    }

    /** An offset from the stock's position, in any orientation. */
    public static Vec3 offset(Vec3 v) {
        return new Vec3(v.x * SCALE, up(v.y), v.z * SCALE);
    }
}
