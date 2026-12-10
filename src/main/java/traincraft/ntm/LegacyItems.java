package traincraft.ntm;

import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModFluidNetItems;
import com.hbm.items.machine.ItemFluidBucket;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import traincraft.Traincraft;

/**
 * Traincraft items retired in favour of NTM ones. They stay registered so old worlds load, are hidden
 * from the creative tab and JEI, and anything a player carries is swapped for its replacement.
 */
@EventBusSubscriber(modid = Traincraft.MODID)
public final class LegacyItems {
    private static final Map<String, List<Supplier<ItemStack>>> REPLACEMENTS = new LinkedHashMap<>();

    static {
        swap("steel_ingot", "hbm:ingot_steel");
        swap("steel_dust", "hbm:powder_steel");
        swap("coal_dust", "hbm:powder_coal");
        swap("graphite", "hbm:ingot_graphite");
        swap("raw_plastic", "hbm:ingot_polymer");
        swap("fine_copper_wire", "hbm:wire_fine_copper");
        swap("electronic_circuit", "hbm:circuit_analog");
        swap("empty_canister", "hbm:canister_empty");
        swap("copper_ingot", "minecraft:copper_ingot");
        swap("copper_ore", "minecraft:copper_ore");
        swap("oil_sands", "hbm:ore_oil_sand");
        swap("petroleum_ore", "hbm:oil_tar_crude");
        put("diesel", () -> ModFluidNetItems.canister_full.get().make(Fluids.DIESEL, 1000));
        put("refined_fuel", () -> ModFluidNetItems.canister_full.get().make(Fluids.KEROSENE, 1000));
        put("diesel_bucket", () -> ItemFluidBucket.make(Fluids.DIESEL));
        put("refined_fuel_bucket", () -> ItemFluidBucket.make(Fluids.KEROSENE));
        // Retired machines come apart into some of what built them, as their blocks do when broken.
        put("open_hearth_furnace", stack("minecraft:nether_bricks", 3), stack("minecraft:iron_ingot", 5));
        put("distillation_tower", stack("hbm:ingot_steel", 4), stack("tc:firebox", 1));
        put("water_wheel", stack("tc:generator", 1), stack("minecraft:oak_log", 2));
        put("wind_mill", stack("tc:generator", 1), stack("tc:propeller", 1));
        put("diesel_generator", stack("tc:diesel_engine", 1), stack("tc:steel_chimney", 1));
    }

    private static void swap(String old, String replacement) { put(old, stack(replacement, 1)); }

    @SafeVarargs
    private static void put(String old, Supplier<ItemStack>... outputs) { REPLACEMENTS.put(old, List.of(outputs)); }

    private static Supplier<ItemStack> stack(String id, int count) {
        return () -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    /** Whether {@code item} is a retired Traincraft item. */
    public static boolean hidden(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return Traincraft.MODID.equals(id.getNamespace()) && REPLACEMENTS.containsKey(id.getPath());
    }

    /** What one of {@code item} becomes, or an empty list if it is not retired. */
    public static List<ItemStack> replacement(Item item) {
        if (!hidden(item)) return List.of();
        List<ItemStack> out = new ArrayList<>();
        for (Supplier<ItemStack> output : REPLACEMENTS.get(BuiltInRegistries.ITEM.getKey(item).getPath())) {
            out.add(output.get());
        }
        return out;
    }

    /** Swaps every retired item in the inventory; returns whether anything changed. */
    public static boolean convert(Player player) {
        Inventory inventory = player.getInventory();
        List<ItemStack> pending = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || !hidden(stack.getItem())) continue;
            for (ItemStack each : replacement(stack.getItem())) {
                int total = each.getCount() * stack.getCount();
                while (total > 0) {
                    int part = Math.min(total, each.getMaxStackSize());
                    pending.add(each.copyWithCount(part));
                    total -= part;
                }
            }
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        for (ItemStack stack : pending) {
            if (!inventory.add(stack) && !stack.isEmpty()) {
                player.drop(stack, false);
            }
        }
        return !pending.isEmpty();
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && player.tickCount % 20 == 0) {
            if (convert(player)) player.inventoryMenu.broadcastChanges();
        }
    }

    private LegacyItems() {}
}
