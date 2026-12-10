package traincraft.vehicle.entity;

import com.hbm.inventory.NTMItemHandler;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.tileentity.machine.MachineFluidContainerIO;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import traincraft.ntm.CarFluids;
import traincraft.production.ProductionRegistry;

/**
 * CE's DieselTrain on NTM fuel: an NTM tank of diesel (any grade) or kerosene, filled from any NTM fluid container
 * in the fuel slot or from a coupled fuel tank car, burned at a rate set by the fuel's NTM combustion energy.
 */
public abstract class DieselLocomotiveEntity extends LocomotiveEntity implements traincraft.ntm.FluidCar {

    public static final int FUEL_SLOTS = 1;
    public static final int CARGO_SLOTS = 9;
    public static final int CANISTER_VOLUME = 1000;

    private static final EntityDataAccessor<Integer> TANK =
            SynchedEntityData.defineId(DieselLocomotiveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> FLUID =
            SynchedEntityData.defineId(DieselLocomotiveEntity.class, EntityDataSerializers.STRING);

    private final FluidTankNTM tank = new FluidTankNTM(Fluids.NONE, spec().tankCapacity());
    private int fuelTicks;
    private int refuelTicks;
    private int drawTicks;
    /** The part of a millibucket burned but not yet taken out of the tank. */
    private double burnDebt;

    protected DieselLocomotiveEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    public int inventorySize() {
        return FUEL_SLOTS + CARGO_SLOTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TANK, 0);
        builder.define(FLUID, "");
    }

    public int getTankCapacity() {
        return spec().tankCapacity();
    }

    /** NTM's tank, for tests and the loading station. */
    public FluidTankNTM fuelTank() {
        return tank;
    }

    /** The fuel in the tank, as the client sees it; {@link Fluids#NONE} when dry. */
    public FluidType fuelType() {
        return CarFluids.byId(entityData.get(FLUID));
    }

    /** The fuel's display name, upstream's {@code getLiquidName}. Empty when dry. */
    public String getFluidName() {
        FluidType type = fuelType();
        return type == Fluids.NONE ? "" : type.getDisplayName().getString();
    }

    @Override
    public int getFuel() {
        return entityData.get(TANK);
    }

    @Override
    public int getFuelScaled(int height) {
        int capacity = getTankCapacity();
        return capacity == 0 ? 0 : Math.abs((int) ((long) getFuel() * height / capacity));
    }

    /** Sets the tank to {@code amount} of plain diesel, or of the fuel already in it. */
    @Override
    public void restoreFuel(int amount) {
        FluidType type = tank.getFill() > 0 ? tank.getTankType() : Fluids.DIESEL;
        tank.resetTank();
        int fill = Math.clamp(amount, 0, getTankCapacity());
        if (fill > 0) {
            tank.fill(type, fill, true);
        }
        sync();
    }

    /** Whether the fuel slot takes this: a Traincraft canister or any NTM container of locomotive fuel. */
    public static boolean acceptsFuel(ItemStack stack) {
        return legacyCanister(stack) != Fluids.NONE || CarFluids.isFuel(MachineFluidContainerIO.heldFluid(stack));
    }

    private static FluidType legacyCanister(ItemStack stack) {
        if (stack.is(ProductionRegistry.item("diesel"))) return Fluids.DIESEL;
        if (stack.is(ProductionRegistry.item("refined_fuel"))) return Fluids.KEROSENE;
        return Fluids.NONE;
    }

    @Override
    public FluidTankNTM ntmTank() {
        return tank;
    }

    @Override
    public boolean allows(FluidType type) {
        return takes(type);
    }

    /** Whether {@code type} may go into the tank now: fuel, and the same fuel unless the tank is empty. */
    private boolean takes(FluidType type) {
        return CarFluids.isFuel(type) && (tank.getFill() == 0 || tank.getTankType() == type);
    }

    private void sync() {
        if (tank.getFill() <= 0 && tank.getTankType() != Fluids.NONE) {
            tank.resetTank();
        }
        entityData.set(TANK, tank.getFill());
        entityData.set(FLUID, CarFluids.id(tank.getFill() > 0 ? tank.getTankType() : Fluids.NONE));
    }

    /** Ran dry under way: the engine dies once it has rolled to a stand, not while it is still running on. */
    private boolean stalling;

    @Override
    protected void tickFuel(int consumption) {
        if (++fuelTicks >= 100) {
            fuelTicks = 0;
            burn(consumption);
        }
        if (tank.getFill() > 0) {
            stalling = false;
        } else if (stalling && traincraft.track.TrackMovement.planarSpeed(this) < 1.0E-4) {
            stalling = false;
            setEngineOn(false);
        }
    }


    private void burn(int consumption) {
        if (tank.getFill() > 1 && isEngineOn()) {
            burnDebt += CarFluids.burnEquivalent(tank.getTankType(), consumption);
            int burned = (int) burnDebt;
            burnDebt -= burned;
            int remaining = tank.getFill() - burned;
            tank.setFill(Math.max(0, remaining));
            if (remaining < 0) stalling = true;
            sync();
        }
    }

    /** CE's {@code liquidInSlot}: every eighth tick one container empties into the tank. */
    @Override
    protected void refuelFromSlot() {
        drawFromTankCart();
        if (++refuelTicks % 8 != 0 || !(level() instanceof ServerLevel)) {
            sync();
            return;
        }
        ItemStack stack = getItem(FUEL_SLOT);
        if (stack.isEmpty()) {
            sync();
            return;
        }
        if (!loadCanister(stack)) {
            loadContainer(stack);
        }
        sync();
    }

    /** Traincraft's own canisters, as NTM diesel and kerosene, until they are retired. */
    private boolean loadCanister(ItemStack stack) {
        FluidType fuel = legacyCanister(stack);
        if (fuel == Fluids.NONE) {
            return false;
        }
        if (takes(fuel) && tank.getFill() + CANISTER_VOLUME <= getTankCapacity()) {
            tank.fill(fuel, CANISTER_VOLUME, true);
            stack.shrink(1);
            returnContainer(new ItemStack(com.hbm.items.ModItems.canister_empty.get()));
            setChanged();
        }
        return true;
    }

    /** Any NTM container of fuel: canisters, fluid tanks, barrels. */
    private void loadContainer(ItemStack stack) {
        FluidType held = MachineFluidContainerIO.heldFluid(stack);
        if (!takes(held)) {
            return;
        }
        if (tank.getFill() == 0 && tank.getTankType() != held) {
            tank.setTankType(held);
        }
        NTMItemHandler slots = new NTMItemHandler(2);
        slots.setStackInSlot(0, stack);
        if (MachineFluidContainerIO.load(tank, slots, 0, 1)) {
            ItemStack rest = slots.getStackInSlot(0);
            setItem(FUEL_SLOT, rest.isEmpty() ? ItemStack.EMPTY : rest);
            ItemStack emptied = slots.getStackInSlot(1);
            if (!emptied.isEmpty()) {
                returnContainer(emptied);
            }
            setChanged();
        }
    }

    private void returnContainer(ItemStack emptied) {
        if (!placeInCargo(this, FUEL_SLOT + 1, emptied)) {
            spawnAtLocation(emptied, 1.0F);
        }
    }

    /** Ten ticks apart, a running locomotive draws from a coupled tank car or B-unit carrying fuel. */
    private void drawFromTankCart() {
        if (!isEngineOn() || ++drawTicks % 10 != 0 || tank.getFill() + TenderEntity.DRAW > getTankCapacity()) {
            return;
        }
        for (RollingStockEntity linked : new RollingStockEntity[] {cartLinked1, cartLinked2}) {
            if (!(linked instanceof TankCartEntity cart)) {
                continue;
            }
            FluidTankNTM source = cart.ntmTank();
            FluidType type = source.getTankType();
            if (source.getFill() <= 0 || !takes(type)) {
                continue;
            }
            int drawn = cart.drain(TenderEntity.DRAW);
            if (drawn > 0) {
                tank.fill(type, drawn, true);
                sync();
                return;
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        tank.resetTank();
        if (input.contains("ntm")) {
            tank.readCarried(input, "ntm");
        } else {
            // Saved before the NTM tank: "Diesel" or "RefinedFuel" by Traincraft's own names.
            int amount = Math.clamp(input.getInt("tankAmount"), 0, getTankCapacity());
            String name = input.contains("tankFluid", net.minecraft.nbt.Tag.TAG_STRING) ? input.getString("tankFluid") : "Diesel";
            FluidType type = CarFluids.fromLegacyFuel(name);
            if (amount > 0) {
                tank.fill(type == Fluids.NONE ? Fluids.DIESEL : type, amount, true);
            }
        }
        burnDebt = input.getDouble("burnDebt");
        sync();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        tank.writeCarried(output, "ntm");
        output.putDouble("burnDebt", burnDebt);
    }
}
