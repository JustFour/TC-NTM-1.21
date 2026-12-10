package traincraft.vehicle.inventory;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import traincraft.bootstrap.MenuRegistry;
import traincraft.vehicle.entity.NukeFlatFreightEntity;

/**
 * The special flat's screen: the Gadget's six parts laid out as the Gadget block's own screen has them -- the four
 * lenses in the corners, the core between them, the wiring on the bomb's flank -- with the Gadget itself in a slot of
 * its own beside them, and the firing desk to the right, which arrives here as container button clicks.
 */
public class NukeFlatMenu extends FreightMenu {

    /** GUI coordinates: the six parts where the block's own screen has them, the Gadget in the desk column. */
    public static final int[][] SLOT_POSITIONS = {
        {178, 22}, // the Gadget itself, above the timer
        {26, 51}, // wiring, in the middle of the lenses as the block has it
        {8, 33}, // lenses
        {44, 33},
        {8, 69},
        {44, 69},
        {98, 51}, // core, on the bomb's flank beside the green window
    };

    private final NukeFlatFreightEntity wagon;

    public NukeFlatMenu(int containerId, Inventory playerInventory, NukeFlatFreightEntity wagon) {
        super(MenuRegistry.NUKE_FLAT.get(), containerId, wagon, 1);
        this.wagon = wagon;
        for (int slot = 0; slot < NukeFlatFreightEntity.SLOTS; slot++) {
            int index = slot;
            addSlot(new Slot(wagon, slot, SLOT_POSITIONS[slot][0], SLOT_POSITIONS[slot][1]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return wagon.canPlaceItem(index, stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return wagon.countdown() < 0;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        addPlayerSlots(playerInventory, 100);
    }

    public NukeFlatFreightEntity wagon() {
        return wagon;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return wagon.pressButton(player, id);
    }
}
