package traincraft.vehicle.entity;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import traincraft.ntm.ContainerSlots;
import traincraft.ntm.FluidCar;
import traincraft.ntm.NtmTankHandler;
import traincraft.vehicle.inventory.TenderMenu;
import traincraft.vehicle.simulation.CargoTank;

/** A tender: coal-type fuel in its slots and an NTM water tank the loading station can fill. */
public abstract class TenderEntity extends FreightEntity implements FluidCar {

    public static final int SLOTS = 16;
    public static final int WATER_SLOT = 0;
    public static final int DRAW = 100;

    private static final EntityDataAccessor<Integer> WATER =
            SynchedEntityData.defineId(TenderEntity.class, EntityDataSerializers.INT);

    private final FluidTankNTM tank = new FluidTankNTM(Fluids.WATER, spec().tankCapacity());
    private final NtmTankHandler handler = new NtmTankHandler(tank, TenderEntity::isWater);

    protected TenderEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    static boolean isWater(FluidType type) {
        return type == Fluids.WATER;
    }

    @Override
    protected int cargoSlots() {
        return SLOTS;
    }

    /** The coal heap on the model shows the fuel slots; the water container's slot is not fuel. */
    @Override
    protected boolean countsAsLoad(int slot) {
        return slot != WATER_SLOT;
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

    @Override
    public FluidTankNTM ntmTank() {
        return tank;
    }

    @Override
    public boolean allows(FluidType type) {
        return isWater(type);
    }

    @Override
    public IFluidHandler tank() {
        return handler;
    }

    public void fillWater(int millibuckets) {
        tank.fill(Fluids.WATER, millibuckets, true);
        entityData.set(WATER, tank.getFill());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new TenderMenu(containerId, inventory, this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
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
