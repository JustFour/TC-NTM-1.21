package traincraft.development.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.hbm.inventory.fluid.Fluids;
import com.hbm.items.ModFluidNetItems;
import com.hbm.tileentity.machine.MachineFluidContainerIO;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;

import traincraft.ntm.LegacyItems;
import traincraft.structure.StructureRegistry;

/** Phase 4 of the NTM fork: Traincraft's own resources, ores and machines give way to NTM's. */
final class NtmResourceGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ntm_retired_items_convert_in_the_inventory", NtmResourceGameTests::convert);
        tests.put("ntm_old_copper_ore_drops_raw_copper", NtmResourceGameTests::ore);
        tests.put("ntm_retired_machine_comes_apart", NtmResourceGameTests::machine);
        tests.put("ntm_crafting_never_needs_or_makes_retired_items", NtmResourceGameTests::recipes);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static int count(Player player, Item item) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void convert(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().add(new ItemStack(item("tc:steel_ingot"), 64));
        player.getInventory().add(new ItemStack(item("tc:diesel"), 3));
        player.getInventory().add(new ItemStack(item("tc:distillation_tower")));
        player.getInventory().add(new ItemStack(item("tc:electronic_circuit"), 2));
        h.assertTrue(LegacyItems.convert(player), "Something was converted");
        h.assertTrue(count(player, item("hbm:ingot_steel")) == 68, "64 ingots plus 4 from the tower: " + count(player, item("hbm:ingot_steel")));
        h.assertTrue(count(player, item("hbm:circuit_analog")) == 2, "Circuits become analog boards");
        h.assertTrue(count(player, item("tc:firebox")) == 1, "The tower gives back its firebox");
        int diesel = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            h.assertFalse(!stack.isEmpty() && LegacyItems.hidden(stack.getItem()), "No retired item is left: " + stack);
            if (stack.is(ModFluidNetItems.canister_full.get()) && MachineFluidContainerIO.heldFluid(stack) == Fluids.DIESEL) {
                diesel += stack.getCount();
            }
        }
        h.assertTrue(diesel == 3, "Diesel canisters become NTM diesel canisters: " + diesel);
        h.assertFalse(LegacyItems.convert(player), "A second pass has nothing to do");
        h.succeed();
    }

    private static void ore(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, StructureRegistry.COPPER_ORE.get());
        h.getLevel().destroyBlock(h.absolutePos(pos), true);
        h.succeedWhen(() -> {
            h.assertItemEntityPresent(Items.RAW_COPPER, pos, 2.0);
            h.assertItemEntityNotPresent(item("tc:copper_ore"), pos, 2.0);
        });
    }

    private static void machine(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 2, 1);
        h.setBlock(pos, StructureRegistry.WIND_MILL.get());
        h.getLevel().destroyBlock(h.absolutePos(pos), true);
        h.succeedWhen(() -> {
            h.assertItemEntityPresent(item("tc:generator"), pos, 3.0);
            h.assertItemEntityPresent(item("tc:propeller"), pos, 3.0);
            h.assertItemEntityNotPresent(item("tc:wind_mill"), pos, 3.0);
        });
    }

    private static void recipes(GameTestHelper h) {
        List<String> problems = new ArrayList<>();
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            var recipe = holder.value();
            ItemStack result = recipe.getResultItem(h.getLevel().registryAccess());
            if (LegacyItems.hidden(result.getItem())) problems.add(holder.id() + " makes " + result);
            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] options = ingredient.getItems();
                if (options.length > 0 && Arrays.stream(options).allMatch(stack -> LegacyItems.hidden(stack.getItem()))) {
                    problems.add(holder.id() + " needs a retired " + options[0]);
                }
            }
        }
        h.assertTrue(problems.isEmpty(), String.join("; ", problems));
        h.succeed();
    }

    private NtmResourceGameTests() {}
}
