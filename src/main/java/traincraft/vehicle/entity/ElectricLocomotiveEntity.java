package traincraft.vehicle.entity;

import com.hbm.api.energymk2.IBatteryItem;
import com.hbm.api.energymk2.IEnergyProviderMK2;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import traincraft.ntm.OverheadWireBlockEntity;
import traincraft.track.TrackMovement;
import traincraft.vehicle.simulation.HeatState;

/**
 * CE's ElectricTrain on NTM's HE. The locomotive carries its own accumulator and draws as much as a big NTM
 * machine while it runs: from the overhead wire above it (part of NTM's cable network), from an NTM energy
 * store or generator right under the track, and from an NTM battery in its slot.
 */
public abstract class ElectricLocomotiveEntity extends LocomotiveEntity {

    /** HE a tick a running locomotive draws, per horsepower, before the bounds below. */
    public static final double HE_PER_HORSEPOWER = 0.6;
    public static final long MIN_DRAW = 1_000L;
    public static final long MAX_DRAW = 5_000L;
    /** A standing locomotive with its engine on idles at this fraction of its draw. */
    public static final long IDLE_DIVISOR = 20L;
    /** The accumulator holds this many ticks of running, two minutes. */
    public static final long RESERVE_TICKS = 2_400L;
    /** It charges at up to this many times its draw. */
    public static final long CHARGE_FACTOR = 2L;

    private static final EntityDataAccessor<Long> POWER =
            SynchedEntityData.defineId(ElectricLocomotiveEntity.class, EntityDataSerializers.LONG);
    /** True while the engine is on under a wire: the pantograph goes up to it. */
    private static final EntityDataAccessor<Boolean> PANTOGRAPH =
            SynchedEntityData.defineId(ElectricLocomotiveEntity.class, EntityDataSerializers.BOOLEAN);
    /** Client side: how far up the pantograph is, 0 down to 1 at the wire, this tick and the last. */
    private float pantograph, pantographO;

    private long power;

    protected ElectricLocomotiveEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override public int inventorySize() { return 16; }
    @Override public boolean canOverheat() { return false; }
    @Override protected void tickHeat() { setState(HeatState.HOT); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POWER, 0L);
        builder.define(PANTOGRAPH, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            pantographO = pantograph;
            float target = entityData.get(PANTOGRAPH) ? 1.0F : 0.0F;
            // about a second to go up or down
            pantograph += Math.clamp(target - pantograph, -0.05F, 0.05F);
        }
    }

    /** How far the pantograph is raised, 0 folded to 1 at the contact wire. */
    public float pantograph(float partialTicks) {
        return pantographO + (pantograph - pantographO) * partialTicks;
    }

    /** HE a tick this locomotive draws at work. */
    public long drawPerTick() {
        long draw = Math.round(spec().horsePower() * HE_PER_HORSEPOWER);
        return Math.clamp(draw, MIN_DRAW, MAX_DRAW);
    }

    public long getMaxPower() {
        return drawPerTick() * RESERVE_TICKS;
    }

    /** The charge, as the client sees it. */
    /** Whether its pantograph is up against a live wire. */
    public boolean underWire() {
        return entityData.get(PANTOGRAPH);
    }

    public long getPower() {
        return entityData.get(POWER);
    }

    /** Sets the charge, for tests and the harness. */
    public void setPower(long value) {
        power = Math.clamp(value, 0, getMaxPower());
        mirror();
    }

    @Override
    public void restoreFuel(int amount) {
        setPower((long) amount * getMaxPower() / MAX_FUEL);
    }

    /** The shared gauges and the "is it fuelled" question read the fuel store; it shows the charge as a fraction. */
    private void mirror() {
        int scaled = power <= 0 ? 0 : (int) Math.max(1, power * MAX_FUEL / Math.max(1, getMaxPower()));
        fuel.restore(scaled);
        entityData.set(POWER, power);
    }

    @Override
    protected void tickFuel(int consumption) {
        if (isEngineOn() && power > 0) {
            boolean moving = TrackMovement.planarSpeed(this) > 0.01;
            long use = moving ? drawPerTick() : drawPerTick() / IDLE_DIVISOR;
            power = Math.max(0, power - use);
        }
        mirror();
    }

    public static boolean acceptsEnergy(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IBatteryItem;
    }

    @Override
    protected void refuelFromSlot() {
        if (tickCount >= nextWireScan) {
            nextWireScan = tickCount + WIRE_RESCAN_TICKS;
            findWires();
        }
        entityData.set(PANTOGRAPH, isEngineOn() && !wires.isEmpty());
        long budget = Math.min(drawPerTick() * CHARGE_FACTOR, getMaxPower() - power);
        if (budget <= 0) {
            mirror();
            return;
        }
        budget -= fromBattery(budget);
        budget -= fromWires(budget);
        // Order and coordinates are those of ElectricTrain: under the track first, then where a wire hangs.
        for (int offset : new int[] {-1, 2, 3, 4}) {
            if (budget <= 0) break;
            BlockPos pos = BlockPos.containing(getX(), getY() + offset, getZ());
            if (!level().hasChunkAt(pos)) continue;
            BlockEntity below = level().getBlockEntity(pos);
            if (!(below instanceof OverheadWireBlockEntity)) budget -= fromBlock(below, budget);
        }
        mirror();
    }

    /**
     * Masts are up to {@link OverheadWireBlockEntity#SPAN} apart, so the middle of a span is half that from the nearest
     * one; two more cover the locomotive's own length. A double mast hangs its second wire four blocks out.
     */
    public static final int WIRE_REACH_ALONG = (int) Math.ceil(OverheadWireBlockEntity.SPAN / 2) + 2;
    public static final int WIRE_REACH_ACROSS = 5;
    private static final int WIRE_RESCAN_TICKS = 5;
    private final java.util.List<BlockPos> wires = new java.util.ArrayList<>();
    private int nextWireScan;

    /** Masts whose wire spans the track here; the mast block itself stands beside the rails. */
    private long fromWires(long budget) {
        long taken = 0;
        for (BlockPos pos : wires) {
            if (taken >= budget) break;
            if (level().hasChunkAt(pos) && level().getBlockEntity(pos) instanceof OverheadWireBlockEntity wire) {
                taken += fromBlock(wire, budget - taken);
            }
        }
        return taken;
    }

    private void findWires() {
        wires.clear();
        double yaw = Math.toRadians(getYRot());
        boolean alongX = Math.abs(Math.sin(yaw)) > Math.abs(Math.cos(yaw));
        int reachX = alongX ? WIRE_REACH_ALONG : WIRE_REACH_ACROSS;
        int reachZ = alongX ? WIRE_REACH_ACROSS : WIRE_REACH_ALONG;
        BlockPos centre = blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dy = -1; dy <= 4; dy++) {
            for (int dx = -reachX; dx <= reachX; dx++) {
                for (int dz = -reachZ; dz <= reachZ; dz++) {
                    pos.setWithOffset(centre, dx, dy, dz);
                    if (level().hasChunkAt(pos) && level().getBlockEntity(pos) instanceof OverheadWireBlockEntity) {
                        wires.add(pos.immutable());
                    }
                }
            }
        }
        wires.sort(java.util.Comparator.comparingDouble(p -> p.distToCenterSqr(position())));
    }

    private long fromBattery(long budget) {
        ItemStack stack = getItem(FUEL_SLOT);
        if (!(stack.getItem() instanceof IBatteryItem battery)) {
            return 0;
        }
        long taken = Math.min(budget, Math.min(battery.getCharge(stack), battery.getDischargeRate(stack)));
        if (taken <= 0) {
            return 0;
        }
        battery.dischargeBattery(stack, taken);
        power += taken;
        setChanged();
        return taken;
    }

    private long fromBlock(BlockEntity entity, long budget) {
        long taken = 0;
        if (entity instanceof OverheadWireBlockEntity wire) {
            taken = wire.draw(budget);
        } else if (entity instanceof IEnergyProviderMK2 provider) {
            taken = Math.min(budget, Math.min(provider.getPower(), provider.getProviderSpeed()));
            if (taken > 0) {
                provider.setPower(provider.getPower() - taken);
            }
        }
        power += Math.max(0, taken);
        return Math.max(0, taken);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        if (input.contains("power")) {
            power = Math.clamp(input.getLong("power"), 0, getMaxPower());
        } else {
            // Saved before HE: the old charge, as the same fraction of the new accumulator.
            power = (long) fuel.amount() * getMaxPower() / MAX_FUEL;
        }
        mirror();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        output.putLong("power", power);
    }
}
