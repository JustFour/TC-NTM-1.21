package traincraft.ntm;

import java.util.function.Consumer;
import java.util.function.Predicate;

import com.hbm.inventory.NTMItemHandler;
import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.tank.FluidTankNTM;
import com.hbm.tileentity.machine.MachineFluidContainerIO;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** One slot of a rolling-stock inventory that empties NTM fluid containers into an NTM tank. */
public final class ContainerSlots {

    private ContainerSlots() {}

    /**
     * Empties the container in {@code slot} into {@code tank} if it holds a fluid {@code allows} accepts. The
     * emptied container goes to {@code emptied}. Returns whether anything moved.
     */
    public static boolean empty(FluidTankNTM tank, Container container, int slot, Predicate<FluidType> allows,
                                Consumer<ItemStack> emptied) {
        ItemStack stack = container.getItem(slot);
        if (stack.isEmpty()) {
            return false;
        }
        FluidType held = MachineFluidContainerIO.heldFluid(stack);
        if (held == null || held == Fluids.NONE || !allows.test(held)) {
            return false;
        }
        NTMItemHandler slots = new NTMItemHandler(2);
        slots.setStackInSlot(0, stack.copy());
        if (!MachineFluidContainerIO.load(tank, slots, 0, 1)) {
            return false;
        }
        container.setItem(slot, slots.getStackInSlot(0));
        ItemStack out = slots.getStackInSlot(1);
        if (!out.isEmpty()) {
            emptied.accept(out);
        }
        container.setChanged();
        return true;
    }
}
