package traincraft.vehicle.entity;

import com.hbm.inventory.NTMItemHandler;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.inventory.fluid.trait.FT_Flammable;
import com.hbm.items.machine.IItemFluidId;
import com.hbm.tileentity.machine.MachineFluidContainerIO;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import traincraft.ntm.CarFluids;
import traincraft.ntm.NtmTankHandler;
import traincraft.production.ProductionRegistry;
import traincraft.vehicle.inventory.TankMenu;
import traincraft.vehicle.simulation.CargoTank;

/**
 * A tank car on NTM's fluid system.
 *
 * <p>The tank is NTM's own {@link FluidTankNTM}, and the car's six slots work like an NTM tank's: an identifier
 * sets the one fluid the car carries, full containers empty into it, empty containers are filled from it. What a
 * car may carry at all is {@link CarFluids}'s call: ordinary cars refuse molten and highly corrosive fluids, the
 * hazardous-cargo car carries only those, B-units carry only locomotive fuel, and nothing carries antimatter.
 *
 * <p>A wrecked or blasted car loses its cargo, and a flammable cargo goes up in flames around it.
 */
public abstract class TankCartEntity extends FreightEntity implements traincraft.ntm.FluidCar {

    public static final int SLOTS = 6;
    /** An NTM fluid identifier, and where it goes once read. */
    public static final int IDENTIFIER_IN = 0;
    public static final int IDENTIFIER_OUT = 1;
    /** A full container to empty into the car, and the emptied container. */
    public static final int LOAD_IN = 2;
    public static final int LOAD_OUT = 3;
    /** An empty container to fill from the car, and the filled container. */
    public static final int UNLOAD_IN = 4;
    public static final int UNLOAD_OUT = 5;

    private static final EntityDataAccessor<Integer> AMOUNT =
            SynchedEntityData.defineId(TankCartEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> FLUID =
            SynchedEntityData.defineId(TankCartEntity.class, EntityDataSerializers.STRING);

    private final FluidTankNTM tank = new FluidTankNTM(Fluids.NONE, spec().tankCapacity());
    private final NtmTankHandler handler = new NtmTankHandler(tank, this::allows);

    protected TankCartEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    /** The hazardous-cargo car: molten and highly corrosive fluids, nothing else. */
    protected boolean lavaOnly() {
        return false;
    }

    /** A B-unit: locomotive fuel only. */
    protected boolean fuelOnly() {
        return false;
    }

    public CarFluids.Kind kind() {
        return fuelOnly() ? CarFluids.Kind.FUEL : lavaOnly() ? CarFluids.Kind.HAZARDOUS : CarFluids.Kind.ORDINARY;
    }

    public boolean allows(FluidType type) {
        return CarFluids.allows(kind(), type);
    }

    @Override
    protected int cargoSlots() {
        return SLOTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AMOUNT, 0);
        builder.define(FLUID, "");
    }

    // --- What the client sees ----------------------------------------------------------------

    public int getAmount() {
        return entityData.get(AMOUNT);
    }

    /** The fluid the car holds or is set to, by NTM registry name; empty for an unset car. */
    public String getFluidName() {
        return entityData.get(FLUID);
    }

    public FluidType displayedType() {
        return CarFluids.byId(getFluidName());
    }

    public int getTankCapacity() {
        return spec().tankCapacity();
    }

    // --- The tank -----------------------------------------------------------------------------

    /** NTM's tank itself, for the loading station and the locomotives. */
    public FluidTankNTM ntmTank() {
        return tank;
    }

    @Override
    public IFluidHandler tank() {
        return handler;
    }

    /** Fills the car with up to {@code amount} of {@code type}, within its rules; returns what went in. */
    public int fill(FluidType type, int amount) {
        if (!allows(type)) {
            return 0;
        }
        return tank.fill(type, amount, true);
    }

    /** Takes up to {@code amount} out of the car; returns what came out. */
    public int drain(int amount) {
        int drained = Math.min(Math.max(amount, 0), tank.getFill());
        if (drained > 0) {
            tank.setFill(tank.getFill() - drained);
        }
        return drained;
    }

    // --- Fuel for the diesel locomotives, until they read NTM fluids themselves ----------------

    public boolean holdsFuel() {
        return tank.getFill() > 0 && CarFluids.isFuel(tank.getFluid());
    }

    public String fuelName() {
        return holdsFuel() ? CarFluids.legacyFuelName(tank.getFluid()) : "";
    }

    public int drawFuel(String fluid, int millibuckets) {
        if (!holdsFuel() || !fuelName().equals(fluid)) {
            return 0;
        }
        return drain(millibuckets);
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TankMenu(containerId, inventory, this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        exchangeItems();
        if (spec().colours().contains("Full")) {
            setColour(tank.getFill() > 0 ? "Full" : "Empty");
        }
        entityData.set(AMOUNT, tank.getFill());
        entityData.set(FLUID, CarFluids.id(tank.getFluid()));
    }

    /**
     * The six slots, run the way an NTM tank runs them each tick: the identifier first, then a full container
     * in, then an empty one out. NTM's container code works on its own item handler, so the slots are lent to
     * one and taken back.
     */
    private void exchangeItems() {
        NTMItemHandler slots = new NTMItemHandler(SLOTS);
        for (int slot = 0; slot < SLOTS; slot++) {
            slots.setStackInSlot(slot, getItem(slot));
        }
        boolean changed = identify(slots);
        changed |= exchangeCanister(slots);
        ItemStack loading = slots.getStackInSlot(LOAD_IN);
        if (!loading.isEmpty() && allows(MachineFluidContainerIO.heldFluid(loading))) {
            if (tank.getTankType() == Fluids.NONE && tank.getFill() == 0) {
                MachineFluidContainerIO.identify(tank, slots, LOAD_IN);
            }
            changed |= MachineFluidContainerIO.load(tank, slots, LOAD_IN, LOAD_OUT);
        }
        changed |= MachineFluidContainerIO.unload(tank, slots, UNLOAD_IN, UNLOAD_OUT);
        if (!allows(tank.getFluid())) {
            // Nothing should have let a fluid this car may not carry in; if something did, it does not stay.
            tank.resetTank();
            changed = true;
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack now = slots.getStackInSlot(slot);
            if (now != getItem(slot)) {
                setItem(slot, now);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    /** An identifier sets the car's fluid, if the car may carry it; a refused one stays where it was put. */
    private boolean identify(NTMItemHandler slots) {
        ItemStack stack = slots.getStackInSlot(IDENTIFIER_IN);
        if (!(stack.getItem() instanceof IItemFluidId identifier) || !slots.getStackInSlot(IDENTIFIER_OUT).isEmpty()) {
            return false;
        }
        BlockPos at = blockPosition();
        FluidType chosen = identifier.getType(level(), at.getX(), at.getY(), at.getZ(), stack);
        if (!allows(chosen)) {
            return false;
        }
        tank.setTankTypeByIdentifier(chosen);
        slots.setStackInSlot(IDENTIFIER_OUT, stack.copy());
        slots.setStackInSlot(IDENTIFIER_IN, ItemStack.EMPTY);
        return true;
    }

    /**
     * Traincraft's own diesel and refined-fuel canisters, as NTM diesel and kerosene, until they are retired in
     * favour of NTM's canisters.
     */
    private boolean exchangeCanister(NTMItemHandler slots) {
        ItemStack loading = slots.getStackInSlot(LOAD_IN);
        FluidType fuel = loading.is(ProductionRegistry.item("diesel")) ? Fluids.DIESEL
                : loading.is(ProductionRegistry.item("refined_fuel")) ? Fluids.KEROSENE : Fluids.NONE;
        ItemStack empty = new ItemStack(com.hbm.items.ModItems.canister_empty.get());
        if (fuel != Fluids.NONE && allows(fuel)
                && fits(slots, LOAD_OUT, empty)
                && tank.fill(fuel, DieselLocomotiveEntity.CANISTER_VOLUME, false) == DieselLocomotiveEntity.CANISTER_VOLUME) {
            tank.fill(fuel, DieselLocomotiveEntity.CANISTER_VOLUME, true);
            loading.shrink(1);
            slots.setStackInSlot(LOAD_IN, loading.isEmpty() ? ItemStack.EMPTY : loading);
            put(slots, LOAD_OUT, empty);
            return true;
        }
        return false;
    }

    private static boolean fits(NTMItemHandler slots, int slot, ItemStack stack) {
        ItemStack there = slots.getStackInSlot(slot);
        return there.isEmpty()
                || ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize();
    }

    private static void put(NTMItemHandler slots, int slot, ItemStack stack) {
        ItemStack there = slots.getStackInSlot(slot);
        if (there.isEmpty()) {
            slots.setStackInSlot(slot, stack);
        } else {
            there.grow(stack.getCount());
            slots.setStackInSlot(slot, there);
        }
    }

    // --- Accidents ------------------------------------------------------------------------------

    @Override
    protected void onWrecked() {
        super.onWrecked();
        if (level() instanceof ServerLevel server) {
            spill(server);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!isRemoved() && source.is(DamageTypeTags.IS_EXPLOSION) && tank.getFill() > 0) {
            // A blast tears the tank open: the car leaves the rails and its cargo goes with it.
            if (isWrecked()) {
                spill(level);
            } else {
                derailFromCollision(position().subtract(source.getSourcePosition() == null
                        ? position() : source.getSourcePosition()));
            }
        }
        return super.hurtServer(level, source, damage);
    }

    /**
     * The cargo is lost. A flammable one catches: a flash without block damage, the ground around the car on
     * fire and everything near it alight, more of it the fuller the car was.
     */
    public void spill(ServerLevel level) {
        FluidType type = tank.getFluid();
        int fill = tank.getFill();
        if (fill <= 0) {
            return;
        }
        tank.setFill(0);
        entityData.set(AMOUNT, 0);
        if (!type.hasTrait(FT_Flammable.class)) {
            return;
        }
        int radius = Mth.clamp(2 + fill / 25_000, 2, 6);
        float power = Math.min(1.5F + fill / 40_000.0F, 4.0F);
        level.explode(this, getX(), getY() + 1.0, getZ(), power, true, Level.ExplosionInteraction.NONE);
        RandomSource random = getRandom();
        BlockPos centre = blockPosition();
        for (int attempt = 0; attempt < radius * radius * 6; attempt++) {
            BlockPos at = centre.offset(
                    random.nextInt(radius * 2 + 1) - radius, random.nextInt(3) - 1, random.nextInt(radius * 2 + 1) - radius);
            if (level.getBlockState(at).isAir() && BaseFireBlock.canBePlacedAt(level, at, Direction.UP)) {
                level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at));
            }
        }
        for (Entity entity : level.getEntities(this, getBoundingBox().inflate(radius))) {
            entity.igniteForSeconds(8.0F);
        }
        Component message = Component.translatable("tc.tank.spill", fill, type.getDisplayName());
        for (Player player : level.players()) {
            if (player.distanceToSqr(this) < 64.0 * 64.0) {
                player.sendSystemMessage(message);
            }
        }
    }

    // --- Saving ---------------------------------------------------------------------------------

    @Override
    protected void readAdditionalSaveData(CompoundTag input) {
        super.readAdditionalSaveData(input);
        if (input.contains("ntm")) {
            tank.readCarried(input, "ntm");
        } else {
            migrate(input);
        }
    }

    /**
     * A car saved before the NTM tank: its NeoForge tank becomes the matching NTM fluid, its canister fuel NTM
     * diesel or kerosene, and its two container slots move to the load slots.
     */
    private void migrate(CompoundTag input) {
        CargoTank old = new CargoTank(this::getTankCapacity, fluid -> true);
        old.readFromNBT(registryAccess(), input.getCompound("tank"));
        if (old.amount() > 0) {
            FluidType type = Fluids.fromVanillaExact(old.fluid());
            if (type != null && type != Fluids.NONE && allows(type)) {
                tank.fill(type, old.amount(), true);
            }
        }
        int fuel = input.getInt("fuelAmount");
        FluidType fuelType = CarFluids.fromLegacyFuel(input.getString("fuelName"));
        if (fuel > 0 && fuelType != Fluids.NONE && allows(fuelType)) {
            tank.fill(fuelType, fuel, true);
        }
        ItemStack input0 = getItem(0);
        ItemStack output1 = getItem(1);
        setItem(0, ItemStack.EMPTY);
        setItem(1, ItemStack.EMPTY);
        setItem(LOAD_IN, input0);
        setItem(LOAD_OUT, output1);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag output) {
        super.addAdditionalSaveData(output);
        tank.writeCarried(output, "ntm");
    }
}
