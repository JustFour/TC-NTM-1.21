package traincraft.vehicle.inventory;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import traincraft.bootstrap.MenuRegistry;
import traincraft.vehicle.entity.TankCartEntity;

/**
 * The tank car's screen, laid out like an NTM tank: a Fluid Identifier pair top right, a pair
 * that empties containers into the car bottom left and a pair that fills containers from it
 * bottom right.
 */
public class TankMenu extends FreightMenu {

    public static final int[][] SLOT_POSITIONS = {
        {134, 17}, // IDENTIFIER_IN
        {153, 17}, // IDENTIFIER_OUT
        {8, 53}, // LOAD_IN
        {26, 53}, // LOAD_OUT
        {134, 53}, // UNLOAD_IN
        {153, 53}, // UNLOAD_OUT
    };

    private final TankCartEntity tank;

    public TankMenu(int containerId, Inventory playerInventory, TankCartEntity tank) {
        super(MenuRegistry.TANK.get(), containerId, tank, 3);
        this.tank = tank;
        for (int slot = 0; slot < TankCartEntity.SLOTS; slot++) {
            addSlot(new Slot(tank, slot, SLOT_POSITIONS[slot][0], SLOT_POSITIONS[slot][1]));
        }
        addPlayerSlots(playerInventory, 84);
    }

    public TankCartEntity tank() {
        return tank;
    }
}
