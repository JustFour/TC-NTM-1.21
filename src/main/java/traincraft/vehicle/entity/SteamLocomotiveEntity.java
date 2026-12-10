package traincraft.vehicle.entity;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import traincraft.ntm.CarFluids;
import traincraft.ntm.ContainerSlots;
import traincraft.ntm.FluidCar;
import traincraft.ntm.NtmTankHandler;
import traincraft.vehicle.simulation.CargoTank;

/** A steam locomotive: coal-type fuel in the firebox and an NTM water tank, topped up from its tender. */
public abstract class SteamLocomotiveEntity extends LocomotiveEntity implements FluidCar {

    public static final int FUEL_SLOTS = 1;
    public static final int WATER_SLOTS = 1;
    public static final int CARGO_SLOTS = 9;

    public static final int WATER_SLOT = 1;

    private static final EntityDataAccessor<Integer> WATER =
            SynchedEntityData.defineId(SteamLocomotiveEntity.class, EntityDataSerializers.INT);

    private final FluidTankNTM tank = new FluidTankNTM(Fluids.WATER, spec().tankCapacity());
    private final NtmTankHandler handler = new NtmTankHandler(tank, TenderEntity::isWater);

    protected SteamLocomotiveEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected boolean startsLit() {
        return true;
    }

    @Override
    public int inventorySize() {
        return FUEL_SLOTS + WATER_SLOTS + CARGO_SLOTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WATER, 0);
    }

    public int getWater() {
        return entityData.get(WATER);
    }

    public int getTankCapacity() {
        return spec().tankCapacity();
    }

    /** The colour the water gauge is drawn in. */
    public int waterColour() {
        return Fluids.WATER.getColor();
    }

    @Override
    public FluidTankNTM ntmTank() {
        return tank;
    }

    @Override
    public boolean allows(FluidType type) {
        return TenderEntity.isWater(type);
    }

    @Override
    public IFluidHandler tank() {
        return handler;
    }

    /** Seeds the tank. Used by the capture harness so a shot is not of a dry locomotive. */
    public void fillWater(int millibuckets) {
        tank.fill(Fluids.WATER, millibuckets, true);
        entityData.set(WATER, tank.getFill());
    }

    /** The water gauge, scaled to {@code height} pixels. */
    public int getWaterScaled(int height) {
        int capacity = getTankCapacity();
        return capacity == 0 ? 0 : Math.abs(getWater() * height / capacity);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }

        int amount = tank.getFill();
        if (isFuelled() && amount <= 1) {
            // Fuelled but dry: the fire is lit and there is nothing to boil.
            setDeltaMovement(getDeltaMovement().multiply(0.94, 1.0, 0.94));
        }

        if (getRandom().nextInt(100) == 0 && amount > 0 && isFuelled()) {
            drain(spec().waterConsumption() / 5);
        }
        if (tickCount % 8 == 0) {
            ContainerSlots.empty(tank, this, WATER_SLOT, TenderEntity::isWater, emptied -> {
                if (!placeInCargo(this, WATER_SLOT + 1, emptied)) {
                    spawnAtLocation(emptied, 1.0F);
                }
            });
        }
        entityData.set(WATER, tank.getFill());
    }

    /** The firebox takes coal-type fuel only, from the tender first and then from its own slot. */
    @Override
    protected void refuelFromSlot() {
        if (drawFromTender()) {
            return;
        }
        ItemStack stack = getItem(FUEL_SLOT);
        if (!CarFluids.isSteamFuel(stack) || !(level() instanceof ServerLevel)) {
            return;
        }
        if (fuel.refill(stack.getBurnTime(null))) {
            stack.shrink(1);
            setChanged();
        }
    }

    private boolean drawFromTender() {
        if (!isEngineOn() || tickCount % 10 != 0) {
            return false;
        }
        TenderEntity tender =
                cartLinked1 instanceof TenderEntity first
                        ? first
                        : cartLinked2 instanceof TenderEntity second ? second : null;
        if (tender == null || !(level() instanceof ServerLevel)) {
            return false;
        }
        if (tank.getFill() + TenderEntity.DRAW <= spec().tankCapacity()) {
            int drawn = tender.drain(TenderEntity.DRAW);
            if (drawn > 0) {
                tank.fill(Fluids.WATER, drawn, true);
            }
        }
        for (int slot = TenderEntity.WATER_SLOT + 1; slot < tender.getContainerSize(); slot++) {
            ItemStack stack = tender.getItem(slot);
            if (CarFluids.isSteamFuel(stack) && fuel.refill(stack.getBurnTime(null))) {
                stack.shrink(1);
                tender.setChanged();
                return true;
            }
        }
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        if (input.contains("ntm")) {
            tank.readCarried(input, "ntm");
        } else {
            // Saved before the NTM tank.
            CargoTank old = new CargoTank(this::getTankCapacity);
            old.readFromNBT(registryAccess(), input.getCompound("tank"));
            tank.setFill(Math.min(old.amount(), getTankCapacity()));
        }
        tank.setTankType(Fluids.WATER);
        entityData.set(WATER, tank.getFill());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        tank.writeCarried(output, "ntm");
    }
}
