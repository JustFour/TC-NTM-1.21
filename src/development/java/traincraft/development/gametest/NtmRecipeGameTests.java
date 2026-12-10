package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import traincraft.production.MachineBlockEntity;
import traincraft.production.MachineKind;
import traincraft.production.MachineRecipe;
import traincraft.production.ProductionRegistry;

/** Phase 5 of the NTM fork: Traincraft's parts are built from NTM's plates, motors and coils. */
final class NtmRecipeGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ntm_bogie_is_steel_plates", NtmRecipeGameTests::bogie);
        tests.put("ntm_electric_motor_is_ntm_motors", NtmRecipeGameTests::motor);
        tests.put("ntm_old_steel_bogie_no_longer_works", NtmRecipeGameTests::oldBogie);
        tests.put("ntm_locomotives_take_steel_plates", NtmRecipeGameTests::plates);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static MachineBlockEntity workbench(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlock(pos, ProductionRegistry.BLOCKS.get(MachineKind.WORKBENCH).get().defaultBlockState(), 3);
        return (MachineBlockEntity) h.getLevel().getBlockEntity(pos);
    }

    private static ItemStack made(MachineBlockEntity machine) {
        var recipe = machine.recipe();
        return recipe == null ? ItemStack.EMPTY : recipe.assemble(new MachineRecipe.Inventory(machine.kind, machine));
    }

    private static void bogie(GameTestHelper h) {
        var machine = workbench(h);
        for (int slot : new int[] {1, 3, 5, 7}) machine.setItem(slot, new ItemStack(item("hbm:plate_steel")));
        machine.setItem(4, new ItemStack(item("hbm:ingot_steel")));
        ItemStack out = made(machine);
        h.assertTrue(out.is(ProductionRegistry.item("bogie")) && out.getCount() == 4, "Four steel plates round a steel axle make four bogies: " + out);
        h.succeed();
    }

    private static void motor(GameTestHelper h) {
        var machine = workbench(h);
        machine.setItem(1, new ItemStack(item("hbm:motor")));
        machine.setItem(7, new ItemStack(item("hbm:motor")));
        machine.setItem(3, new ItemStack(item("hbm:plate_iron")));
        machine.setItem(5, new ItemStack(item("hbm:plate_iron")));
        machine.setItem(4, new ItemStack(item("hbm:circuit_analog")));
        h.assertTrue(made(machine).is(ProductionRegistry.item("electric_motor")), "Two NTM motors, iron plates and a board make a traction motor");
        h.succeed();
    }

    private static void oldBogie(GameTestHelper h) {
        var machine = workbench(h);
        for (int slot : new int[] {1, 3, 5, 7}) machine.setItem(slot, new ItemStack(item("hbm:ingot_steel")));
        machine.setItem(4, new ItemStack(item("minecraft:iron_ingot")));
        h.assertTrue(made(machine).isEmpty(), "Bare steel ingots no longer make bogies");
        h.succeed();
    }

    private static void plates(GameTestHelper h) {
        var recipe = h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("tc", "production/diesel_alco_s2_black"));
        h.assertTrue(recipe.isPresent(), "The ALCO S2 recipe loads");
        boolean plate = ((MachineRecipe) recipe.get().value()).inputs().stream().anyMatch(i -> i.ingredient().test(new ItemStack(item("hbm:plate_steel"))));
        boolean ingot = ((MachineRecipe) recipe.get().value()).inputs().stream().anyMatch(i -> i.ingredient().test(new ItemStack(item("hbm:ingot_steel"))));
        h.assertTrue(plate && !ingot, "Rolling stock takes steel plates, not ingots");
        h.succeed();
    }

    private NtmRecipeGameTests() {}
}
