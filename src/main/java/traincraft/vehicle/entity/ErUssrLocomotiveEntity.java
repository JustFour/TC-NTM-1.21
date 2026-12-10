package traincraft.vehicle.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import traincraft.bootstrap.ItemRegistry;
import traincraft.bootstrap.SoundRegistry;
import traincraft.vehicle.definition.Exhaust;
import traincraft.vehicle.definition.VehicleDefinition;
import traincraft.vehicle.definition.VehicleDefinitions;
import traincraft.vehicle.sound.LocomotiveSounds;

public class ErUssrLocomotiveEntity extends SteamLocomotiveEntity {

    private static final Exhaust EXHAUST =
            new Exhaust(
                    ParticleTypes.LARGE_SMOKE, 3, new double[][] {{3.45, 1.9, 0.0}},
                    ParticleTypes.POOF, 2, new double[][] {{3.4, -0.2, 0.8}});

    public ErUssrLocomotiveEntity(EntityType<? extends ErUssrLocomotiveEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public VehicleDefinition spec() {
        return VehicleDefinitions.LOCO_STEAM_ER_USSR;
    }

    @Override
    public LocomotiveSounds sounds() {
        return new LocomotiveSounds(
                SoundRegistry.STEAM_HORN.get(), 0.6F,
                SoundRegistry.STEAM_RUN.get(), 0.4F, 20,
                SoundRegistry.STEAM_RUN.get(), 0.4F, 20,
                true);
    }

    @Override
    public Component getDisplayName() {
        return Component.literal("USSR 0-5-0");
    }

    @Override
    protected Item getDropItem() {
        return ItemRegistry.LOCO_STEAM_ER_USSR.get();
    }

    @Override
    public float optimalDistance(RollingStockEntity other) {
        return 0.53F;
    }

    @Override
    public Exhaust exhaust() {
        return EXHAUST;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(
            Entity passenger, EntityDimensions dimensions, float scale) {
        // on the driver's stool, on the right at the back of the cab looking ahead to the smokebox (model x = 15.3,
        // z = -6 px; the cushion top is 15 px, and the seat point is 0.38 above what the rider sits on)
        double side = Math.toRadians(getYRot());
        return driverSeat(passenger, -0.21, 0.58).add(Math.cos(side) * -0.38, 0.0, Math.sin(side) * -0.38);
    }

    /** Wheels of 4.4 px radius (model px), with the rods worked from them. */
    @Override
    protected double wheelRadius() {
        return 4.4 / 16.0;
    }
}
