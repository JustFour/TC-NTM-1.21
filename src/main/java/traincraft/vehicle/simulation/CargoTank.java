package traincraft.vehicle.simulation;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.function.IntSupplier;
import java.util.function.Predicate;

public final class CargoTank extends FluidTank {

    private final IntSupplier capacitySupplier;

    public CargoTank(IntSupplier capacity) {
        this(capacity, fluid -> fluid == Fluids.WATER);
    }

    public CargoTank(IntSupplier capacity, Predicate<Fluid> accepts) {
        super(0, stack -> accepts.test(stack.getFluid()));
        this.capacitySupplier = capacity;
    }

    @Override
    public int getCapacity() {
        return capacitySupplier.getAsInt();
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        capacity = getCapacity();
        if (amount() >= capacity) return 0;
        return super.fill(stack, action);
    }

    public Fluid fluid() {
        return getFluid().getFluid();
    }

    public int amount() {
        return getFluidAmount();
    }

    public void fill(int millibuckets) {
        fill(Fluids.WATER, millibuckets);
    }

    public void fill(Fluid fluid, int millibuckets) {
        if (millibuckets > 0) fill(new FluidStack(fluid, millibuckets), FluidAction.EXECUTE);
    }

    public void drain(int millibuckets) {
        if (millibuckets > 0) drain(millibuckets, FluidAction.EXECUTE);
    }

    public int moveFrom(IFluidHandler source, int millibuckets) {
        return FluidUtil.tryFluidTransfer(this, source, millibuckets, true).getAmount();
    }

    public ItemStack drainContainer(Container container, int slot) {
        return exchange(container, slot, true);
    }

    public ItemStack fillContainer(Container container, int slot) {
        return exchange(container, slot, false);
    }

    /** Exchange one container, leaving the rest of the stack untouched. */
    private ItemStack exchange(Container container, int slot, boolean drain) {
        ItemStack stack = container.getItem(slot);
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var handler = FluidUtil.getFluidHandler(stack.copyWithCount(1)).orElse(null);
        if (handler == null) return ItemStack.EMPTY;
        FluidStack moved = drain
                ? FluidUtil.tryFluidTransfer(this, handler, Integer.MAX_VALUE, true)
                : FluidUtil.tryFluidTransfer(handler, this, Integer.MAX_VALUE, true);
        if (moved.isEmpty()) return ItemStack.EMPTY;
        container.removeItem(slot, 1);
        return handler.getContainer();
    }
}
