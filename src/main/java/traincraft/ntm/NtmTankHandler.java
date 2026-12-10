package traincraft.ntm;

import java.util.function.Predicate;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * An NTM tank seen through NeoForge's fluid handler, for code that speaks the loader's fluids (the admin book's
 * stock log, other mods). NTM fluids are registered as ordinary fluids too, so the translation is exact; the car's
 * rules still decide what goes in.
 */
public final class NtmTankHandler implements IFluidHandler {

    private final FluidTankNTM tank;
    private final Predicate<FluidType> allows;

    public NtmTankHandler(FluidTankNTM tank, Predicate<FluidType> allows) {
        this.tank = tank;
        this.allows = allows;
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(int index) {
        if (tank.getFill() <= 0 || tank.getFluid() == Fluids.NONE) {
            return FluidStack.EMPTY;
        }
        var fluid = Fluids.toOtherMods(tank.getFluid());
        return fluid == null ? FluidStack.EMPTY : new FluidStack(fluid, tank.getFill());
    }

    @Override
    public int getTankCapacity(int index) {
        return tank.getMaxFill();
    }

    @Override
    public boolean isFluidValid(int index, FluidStack stack) {
        FluidType type = Fluids.fromVanillaExact(stack.getFluid());
        return type != null && type != Fluids.NONE && allows.test(type) && tank.accepts(type);
    }

    @Override
    public int fill(FluidStack stack, FluidAction action) {
        if (stack.isEmpty() || !isFluidValid(0, stack)) {
            return 0;
        }
        return tank.fill(Fluids.fromVanillaExact(stack.getFluid()), stack.getAmount(), action.execute());
    }

    @Override
    public FluidStack drain(FluidStack stack, FluidAction action) {
        FluidStack held = getFluidInTank(0);
        if (stack.isEmpty() || held.isEmpty() || !FluidStack.isSameFluidSameComponents(stack, held)) {
            return FluidStack.EMPTY;
        }
        return drain(stack.getAmount(), action);
    }

    @Override
    public FluidStack drain(int amount, FluidAction action) {
        FluidStack held = getFluidInTank(0);
        if (amount <= 0 || held.isEmpty()) {
            return FluidStack.EMPTY;
        }
        int drained = Math.min(amount, tank.getFill());
        if (action.execute()) {
            tank.setFill(tank.getFill() - drained);
        }
        return held.copyWithAmount(drained);
    }
}
