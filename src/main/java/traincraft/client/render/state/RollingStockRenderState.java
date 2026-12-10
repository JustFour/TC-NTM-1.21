package traincraft.client.render.state;

import traincraft.vehicle.entity.RollingStockEntity;
import traincraft.vehicle.entity.TracksBuilderEntity;

/** Model and animation inputs captured for a single rolling stock draw. */
public final class RollingStockRenderState {
    public String colour;
    public float yaw;
    public float pitch;
    public float wheelAngle;
    public int cargo;
    public boolean working;
    public float spin;
    public int hurtTime;
    public int hurtDir;
    public float damage;
    public float partialTicks;
    /** How far an electric locomotive's pantograph is raised, 0 to 1. */
    public float pantograph;
    /** Lamp flags for VehicleModel.render: always lit for stock without a headlight switch. */
    public int lamps;

    private RollingStockRenderState() {}

    public static RollingStockRenderState capture(RollingStockEntity entity, float partialTicks) {
        RollingStockRenderState state = new RollingStockRenderState();
        state.colour = entity.getColour();
        // Between ticks, like the position: the bare angle turns the body in twentieth-of-a-second steps
        // while it glides along, which on a curve is a visible shudder.
        // rotLerp, not the entity's own lerp: the chord's angle wraps at ±180° heading north.
        state.yaw = net.minecraft.util.Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        state.pitch = net.minecraft.util.Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        state.wheelAngle = entity.wheelAngle(partialTicks);
        state.cargo = entity.filledSlots();
        state.working = entity instanceof TracksBuilderEntity builder && builder.isWorking();
        state.spin = state.working ? (entity.tickCount + partialTicks) * 0.1F : 0.0F;
        state.hurtTime = entity.getHurtTime();
        state.hurtDir = entity.getHurtDir();
        state.damage = entity.getDamage();
        state.partialTicks = partialTicks;
        state.pantograph = entity instanceof traincraft.vehicle.entity.ElectricLocomotiveEntity electric ? electric.pantograph(partialTicks) : 0.0F;
        state.lamps = entity instanceof traincraft.vehicle.entity.LocomotiveEntity loco
                ? (loco.lightsOn() ? traincraft.client.render.models.VehicleModel.LAMPS_ON : 0)
                        | (loco.leadsPlusX() ? traincraft.client.render.models.VehicleModel.LEADS_PLUS_X : 0)
                : traincraft.client.render.models.VehicleModel.LAMPS_ON;
        return state;
    }
}
