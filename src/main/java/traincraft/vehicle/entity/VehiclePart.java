package traincraft.vehicle.entity;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.entity.PartEntity;

import org.jspecify.annotations.Nullable;

/** One clickable segment of a vehicle; every interaction lands on the parent. A solid part also blocks movement. */
public class VehiclePart extends PartEntity<Entity> {

    private final double offset;
    private final EntityDimensions size;
    private final boolean solid;

    public VehiclePart(Entity parent, double offset, float width, float height, boolean solid) {
        super(parent);
        this.offset = offset;
        this.size = EntityDimensions.scalable(width, height);
        this.solid = solid;
        refreshDimensions();
    }

    public double offset() {
        return offset;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {}

    @Override
    public boolean isPickable() {
        return getParent().isPickable();
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return getParent().getPickResult();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return getParent().interact(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float damage) {
        return getParent().hurt(source, damage);
    }

    @Override
    public boolean canBeCollidedWith() {
        return solid && getParent().canBeCollidedWith();
    }

    @Override
    public boolean canCollideWith(Entity other) {
        return solid && other != getParent() && !getParent().hasPassenger(other) && getParent().canCollideWith(other);
    }

    @Override
    public boolean is(Entity other) {
        return this == other || getParent() == other;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
