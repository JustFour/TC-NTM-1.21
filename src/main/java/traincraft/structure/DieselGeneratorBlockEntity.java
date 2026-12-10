package traincraft.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import com.hbm.inventory.NTMItemHandler;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.tileentity.machine.MachineFluidContainerIO;

import traincraft.ntm.CarFluids;
import traincraft.production.ProductionRegistry;

public class DieselGeneratorBlockEntity extends GeneratorBlockEntity implements Container, MenuProvider {

    public static final int SLOTS = 2;
    public static final int INPUT_SLOT = 0;
    public static final int OUTPUT_SLOT = 1;
    public static final int TANK_CAPACITY = 30000;
    public static final int CANISTER_VOLUME = 1000;
    private static final int FUEL_PER_BURN = 50;
    private static final int BURN_TICKS = 8;
    private static final int ENERGY_PER_TICK = 70;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final FluidTankNTM tank = new FluidTankNTM(Fluids.NONE, TANK_CAPACITY);
    private double burnDebt;
    private int burnTime;
    private boolean powered;

    public DieselGeneratorBlockEntity(BlockPos pos, BlockState blockState) {
        super(Kind.DIESEL, pos, blockState);
    }

    public int diesel() {
        return tank.getFill();
    }

    public FluidTankNTM fuelTank() {
        return tank;
    }

    public int burnTime() {
        return burnTime;
    }

    public void setPowered(boolean value) {
        powered = value;
        setChanged();
    }

    @Override
    protected void produce() {
        loadFuel();
        if (burnTime > 0) {
            burnTime--;
            receive(ENERGY_PER_TICK);
        }
        if (powered && burnTime == 0 && kind().capacity - stored() >= ENERGY_PER_TICK) {
            // burnDebt is fuel already taken out of the tank and not yet burned.
            double need = CarFluids.burnEquivalent(tank.getTankType(), FUEL_PER_BURN);
            int buy = (int) Math.ceil(Math.max(0.0, need - burnDebt));
            if (tank.getFill() > 0 && tank.getFill() >= buy) {
                tank.setFill(tank.getFill() - buy);
                burnDebt += buy - need;
                if (tank.getFill() == 0) {
                    tank.resetTank();
                }
                burnTime = BURN_TICKS;
                setChanged();
            }
        }
        if (spinning() != burnTime > 0) {
            setState(burnTime > 0 ? 1 : 0);
        }
    }

    /**
     * The input slot takes Traincraft's canisters (as NTM diesel and kerosene, until they are retired) and any NTM
     * container of diesel or kerosene; the emptied container goes to the output slot. One fuel at a time.
     */
    private void loadFuel() {
        ItemStack input = getItem(INPUT_SLOT);
        if (input.isEmpty()) {
            return;
        }
        FluidType legacy = input.is(ProductionRegistry.item("diesel")) ? Fluids.DIESEL
                : input.is(ProductionRegistry.item("refined_fuel")) ? Fluids.KEROSENE : Fluids.NONE;
        FluidType held = legacy != Fluids.NONE ? legacy : MachineFluidContainerIO.heldFluid(input);
        if (!CarFluids.isFuel(held) || tank.getFill() > 0 && tank.getTankType() != held) {
            return;
        }
        if (legacy != Fluids.NONE) {
            ItemStack output = getItem(OUTPUT_SLOT);
            ItemStack empty = new ItemStack(com.hbm.items.ModItems.canister_empty.get());
            if (tank.getFill() + CANISTER_VOLUME <= TANK_CAPACITY
                    && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, empty) && output.getCount() < output.getMaxStackSize())) {
                tank.fill(legacy, CANISTER_VOLUME, true);
                input.shrink(1);
                if (output.isEmpty()) {
                    setItem(OUTPUT_SLOT, empty);
                } else {
                    output.grow(1);
                }
                setChanged();
            }
            return;
        }
        if (tank.getFill() == 0 && tank.getTankType() != held) {
            tank.setTankType(held);
        }
        NTMItemHandler slots = new NTMItemHandler(2);
        slots.setStackInSlot(0, input.copy());
        slots.setStackInSlot(1, getItem(OUTPUT_SLOT).copy());
        if (MachineFluidContainerIO.load(tank, slots, 0, 1)) {
            setItem(INPUT_SLOT, slots.getStackInSlot(0));
            setItem(OUTPUT_SLOT, slots.getStackInSlot(1));
            setChanged();
        }
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ContainerHelper.removeItem(items, slot, amount);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public Component getDisplayName() {
        return Component.literal("Diesel Generator");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new DieselGeneratorMenu(containerId, inventory, this);
    }

    @Override
    protected void loadAdditional(CompoundTag input, HolderLookup.Provider registries) {
        super.loadAdditional(input, registries);
        ContainerHelper.loadAllItems(input, items, registries);
        tank.resetTank();
        if (input.contains("ntm")) {
            tank.readCarried(input, "ntm");
        } else if (input.getInt("diesel") > 0) {
            tank.fill(Fluids.DIESEL, Math.min(input.getInt("diesel"), TANK_CAPACITY), true);
        }
        burnDebt = input.getDouble("burnDebt");
        burnTime = input.getInt("burnTime");
        powered = input.getBoolean("powered");
    }

    @Override
    protected void saveAdditional(CompoundTag output, HolderLookup.Provider registries) {
        super.saveAdditional(output, registries);
        ContainerHelper.saveAllItems(output, items, registries);
        tank.writeCarried(output, "ntm");
        output.putDouble("burnDebt", burnDebt);
        output.putInt("burnTime", burnTime);
        output.putBoolean("powered", powered);
    }
}
