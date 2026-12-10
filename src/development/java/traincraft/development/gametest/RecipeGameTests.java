package traincraft.development.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import traincraft.bootstrap.ItemRegistry;
import traincraft.production.MachineBlockEntity;
import traincraft.production.MachineKind;
import traincraft.production.MachineRecipe;
import traincraft.production.ProductionRegistry;
import traincraft.vehicle.item.PlayableStock;

/** Every recipe the mod ships crafts what it says: a stack per ingredient goes in, the result comes out. */
final class RecipeGameTests {
    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("every_recipe_crafts", RecipeGameTests::everyRecipeCrafts);
        tests.put("assembly_tiers_gate_recipes", RecipeGameTests::tiers);
        tests.put("track_recipes_live_in_the_assembly_machine", RecipeGameTests::trackAssemblyRecipes);
    }

    private static ItemStack sample(Ingredient ingredient, int count) {
        return java.util.Arrays.stream(ingredient.getItems()).findFirst().map(stack -> stack.copyWithCount(count)).orElse(ItemStack.EMPTY);
    }

    private static MachineBlockEntity machine(GameTestHelper h, MachineKind kind, int index) {
        var pos = h.absolutePos(new BlockPos(1 + index % 4, 2, 1 + index / 4));
        h.getLevel().setBlock(pos, ProductionRegistry.BLOCKS.get(kind).get().defaultBlockState(), 3);
        return (MachineBlockEntity) h.getLevel().getBlockEntity(pos);
    }

    private static void everyRecipeCrafts(GameTestHelper h) {
        var level = h.getLevel();
        List<String> failures = new ArrayList<>();
        int checked = 0;
        Map<MachineKind, MachineBlockEntity> machines = new java.util.EnumMap<>(MachineKind.class);
        int index = 0;
        for (MachineKind kind : MachineKind.values()) machines.put(kind, machine(h, kind, index++));
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            if (!holder.id().getNamespace().equals("tc")) continue;
            Recipe<?> recipe = holder.value();
            checked++;
            String name = holder.id().toString();
            ItemStack made;
            if (recipe instanceof ShapedRecipe shaped) {
                List<ItemStack> stacks = new ArrayList<>();
                for (Ingredient ingredient : shaped.getIngredients()) stacks.add(sample(ingredient, 1));
                CraftingInput input = CraftingInput.of(shaped.getWidth(), shaped.getHeight(), stacks);
                made = shaped.matches(input, level) ? shaped.assemble(input, level.registryAccess()) : ItemStack.EMPTY;
            } else if (recipe instanceof ShapelessRecipe shapeless) {
                List<ItemStack> stacks = new ArrayList<>();
                for (Ingredient ingredient : shapeless.getIngredients()) stacks.add(sample(ingredient, 1));
                while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
                CraftingInput input = CraftingInput.of(3, 3, stacks);
                made = shapeless.matches(input, level) ? shapeless.assemble(input, level.registryAccess()) : ItemStack.EMPTY;
            } else if (recipe instanceof AbstractCookingRecipe cooking) {
                SingleRecipeInput input = new SingleRecipeInput(sample(cooking.getIngredients().get(0), 1));
                made = cooking.matches(input, level) ? cooking.assemble(input, level.registryAccess()) : ItemStack.EMPTY;
            } else if (recipe instanceof MachineRecipe machineRecipe) {
                if (!PlayableStock.playable(machineRecipe.result())) {
                    // a vehicle whose model is not remade has no row until it is
                    checked--;
                    continue;
                }
                MachineKind kind = java.util.Arrays.stream(MachineKind.values()).filter(k -> k.id.equals(machineRecipe.machine())).findFirst().orElseThrow();
                MachineBlockEntity machine = machines.get(kind);
                machine.clearContent();
                for (MachineRecipe.Input input : machineRecipe.inputs()) machine.setItem(input.slot(), sample(input.ingredient(), input.count()));
                MachineRecipe found = machine.recipe();
                made = found == null ? ItemStack.EMPTY : found.assemble(new MachineRecipe.Inventory(kind, machine));
                if (found != null && !ItemStack.isSameItemSameComponents(made, machineRecipe.result().copy())) {
                    failures.add(name + " resolves to " + made);
                    continue;
                }
            } else {
                failures.add(name + " has an unexpected type " + recipe.getType());
                continue;
            }
            if (made.isEmpty()) failures.add(name + " does not craft from its own ingredients");
        }
        h.assertTrue(checked > 200, "Expected the playable recipes, checked " + checked);
        h.assertTrue(failures.isEmpty(), failures.size() + " recipes fail: " + String.join("; ", failures.subList(0, Math.min(10, failures.size()))));
        h.succeed();
    }

    private static void tiers(GameTestHelper h) {
        var tierOne = machine(h, MachineKind.ASSEMBLY_I, 0);
        var tierThree = machine(h, MachineKind.ASSEMBLY, 1);
        MachineRecipe vl10 = null;
        for (var holder : h.getLevel().getRecipeManager().getAllRecipesFor(ProductionRegistry.RECIPE_TYPE.get())) {
            if (holder.value().result().is(ItemRegistry.LOCO_ELECTRIC_VL10.get())) {
                vl10 = holder.value();
            }
        }
        h.assertTrue(vl10 != null, "The remade VL10 keeps its row");
        for (var machine : new MachineBlockEntity[] {tierOne, tierThree}) {
            machine.clearContent();
            for (MachineRecipe.Input input : vl10.inputs()) machine.setItem(input.slot(), sample(input.ingredient(), input.count()));
        }
        h.assertTrue(tierThree.recipe() != null, "Table III assembles the VL10");
        h.assertTrue(tierOne.recipe() == null, "Table I does not assemble a tier three locomotive");
        h.succeed();
    }
    /**
     * The basic track recipes moved from the crafting table to NTM's assembly machine:
     * every one is present, asks for 250 mB of mazut and yields a Traincraft track.
     */
    private static void trackAssemblyRecipes(GameTestHelper h) {
        String[] names = {
                "tc.track_large_slope_ballast_1", "tc.track_large_slope_gravel_1", "tc.track_large_slope_wood_1",
                "tc.track_large_switch_1", "tc.track_large_turn_1", "tc.track_long_straight_1",
                "tc.track_medium_parallel_switch_1", "tc.track_medium_straight_1", "tc.track_medium_switch_1",
                "tc.track_medium_turn_1", "tc.track_slope_ballast_1", "tc.track_slope_gravel_1",
                "tc.track_slope_wood_1", "tc.track_small_road_crossing_1", "tc.track_small_road_crossing_1_1",
                "tc.track_small_road_crossing_2_1", "tc.track_small_straight_1", "tc.track_small_straight_2",
                "tc.track_two_ways_crossing_1", "tc.track_very_large_slope_ballast_1",
                "tc.track_very_large_slope_gravel_1", "tc.track_very_large_slope_wood_1",
                "tc.track_very_large_turn_1", "tc.track_very_long_straight_1"};
        var rows = com.hbm.inventory.recipes.AssemblyMachineRecipes.INSTANCE.recipes();
        List<String> failures = new ArrayList<>();
        for (String name : names) {
            com.hbm.inventory.recipes.loader.GenericRecipe recipe = rows.stream()
                    .filter(row -> row.name != null && row.name.equals(name)).findFirst().orElse(null);
            if (recipe == null) {
                failures.add(name + " is missing");
                continue;
            }
            com.hbm.inventory.fluid.FluidStack[] fluids = recipe.inputFluid == null
                    ? new com.hbm.inventory.fluid.FluidStack[0] : recipe.inputFluid;
            boolean mazut = java.util.Arrays.stream(fluids).anyMatch(fluid -> fluid != null
                    && fluid.type == com.hbm.inventory.fluid.Fluids.HEATINGOIL && fluid.fill == 250);
            if (!mazut) failures.add(name + " does not ask for 250 mB of mazut");
            ItemStack[] outputs = recipe.outputItem == null ? new ItemStack[0] : recipe.outputItem;
            boolean track = java.util.Arrays.stream(outputs).anyMatch(out -> out != null && !out.isEmpty()
                    && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(out.getItem()).getPath().startsWith("track_"));
            if (!track) failures.add(name + " does not yield a track");
        }
        h.assertTrue(failures.isEmpty(), failures.size() + " assembly track recipes are wrong: "
                + String.join("; ", failures));
        h.succeed();
    }
}
