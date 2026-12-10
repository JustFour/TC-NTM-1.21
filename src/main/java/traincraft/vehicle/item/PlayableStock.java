package traincraft.vehicle.item;

import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import traincraft.Traincraft;
import traincraft.item.ZeppelinItem;

/**
 * The stock a player may see and make for now: the vehicles whose models have been remade, and the tracks builder.
 * Everything else stays registered so old worlds keep loading, but is left out of the creative tabs, the recipe
 * book, JEI, the machines and the villagers' offers until its model is remade.
 */
public final class PlayableStock {

    /** Registry names of the stock whose model has been remade. Add a vehicle here when its model is. */
    public static final Set<String> REMADE = Set.of("loco_diesel_chme3", "loco_electric_vl10", "loco_steam_er_ussr", "tender_er_ussr",
            "freight_closed_red_brown", "freight_open_red_brown", "tank_tank_wagon_grey", "freight_flat_cart_wood_logs", "freight_nuke_flat");

    /** The one piece of stock that stays in reach without a remade model: the shield that lays the line. */
    public static final String BUILDER = "passenger_tracks_builder";

    public static boolean playable(ItemStack stack) {
        return playable(stack.getItem());
    }

    public static boolean playable(Item item) {
        if (!isStock(item)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return Traincraft.MODID.equals(id.getNamespace())
                && (REMADE.contains(id.getPath()) || BUILDER.equals(id.getPath()));
    }

    /** Rolling stock and airships: the vehicles the trains tab used to list. */
    public static boolean isStock(Item item) {
        return item instanceof RollingStockItem || item instanceof ZeppelinItem;
    }

    private PlayableStock() {}
}
