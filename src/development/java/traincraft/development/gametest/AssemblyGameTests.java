package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import traincraft.bootstrap.ItemRegistry;
import traincraft.production.MachineBlockEntity;
import traincraft.production.MachineKind;
import traincraft.production.MachineRecipe;
import traincraft.production.ProductionRegistry;
import traincraft.vehicle.item.PlayableStock;

/** CE's assembly table rows for locomotives whose models are not remade: they keep no row until they are. */
final class AssemblyGameTests {
    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("sd40_assembly", h -> hiddenAssembly(h, ItemRegistry.LOCO_DIESEL_SD40, DyeColor.RED,
                new Object[] {"controls", 2, "bogie", 6, "steel_frame", 2, "steel_ingot", 2, "steel_chimney", 1, "steel_cab", 1, "electric_motor", 6, "diesel_engine", 6, "generator", 4}));
        tests.put("sd70_assembly", h -> hiddenAssembly(h, ItemRegistry.LOCO_DIESEL_SD70, DyeColor.ORANGE,
                new Object[] {"controls", 2, "bogie", 6, "steel_frame", 2, "steel_ingot", 2, "steel_chimney", 1, "steel_cab", 1, "electric_motor", 4, "diesel_engine", 4, "generator", 4}));
        tests.put("v60_assembly", h -> hiddenAssembly(h, ItemRegistry.LOCO_DIESEL_V60, DyeColor.CYAN,
                new Object[] {"controls", 1, "bogie", 2, "steel_frame", 2, "steel_ingot", 2, null, 0, "steel_cab", 1, "transmission", 1, "diesel_engine", 3}));
        tests.put("br_e69_assembly", h -> hiddenAssembly(h, ItemRegistry.LOCO_ELECTRIC_BR_E69, DyeColor.GREEN,
                new Object[] {"controls", 2, "bogie", 3, "steel_frame", 2, "steel_ingot", 1, "steel_chimney", 1, "steel_cab", 1, "transformer", 2, "electric_motor", 2, "red_copper_wire", 2}));
        tests.put("e10_assembly", h -> hiddenAssembly(h, ItemRegistry.LOCO_ELECTRIC_E10, DyeColor.BROWN,
                new Object[] {"controls", 2, "bogie", 2, "steel_frame", 2, "steel_ingot", 2, "steel_chimney", 2, "steel_cab", 1, "electric_motor", 1, "transformer", 2}));
        tests.put("transmission_takes_a_diesel_canister", AssemblyGameTests::transmission);
    }

    private static void hiddenAssembly(GameTestHelper h, DeferredHolder<Item, ?> item, DyeColor dye, Object[] slots) {
        var machine = machine(h, MachineKind.ASSEMBLY);
        for (int slot = 0; slot * 2 < slots.length; slot++) {
            Object part = slots[slot * 2];
            if (part == null) continue;
            Item ingredient = part instanceof Item vanilla ? vanilla : TestParts.item((String) part);
            machine.setItem(slot, new ItemStack(ingredient, (Integer) slots[slot * 2 + 1]));
        }
        machine.setItem(9, new ItemStack(net.minecraft.world.item.DyeItem.byColor(dye)));
        h.assertFalse(PlayableStock.playable(item.get()), "The locomotive is out of reach: " + item.getId());
        h.assertTrue(machine.recipe() == null, "A hidden locomotive keeps no assembly row");
        h.succeed();
    }

    private static void transmission(GameTestHelper h) {
        var machine = machine(h, MachineKind.WORKBENCH);
        for (int slot : new int[] {1, 3, 5, 7}) machine.setItem(slot, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("hbm:bolt_steel"))));
        machine.setItem(4, com.hbm.items.ModFluidNetItems.canister_full.get().make(com.hbm.inventory.fluid.Fluids.DIESEL, 1000));
        h.assertTrue(machine.recipe() == null, "A diesel canister is not gearbox oil");
        machine.setItem(4, com.hbm.items.ModFluidNetItems.canister_full.get().make(com.hbm.inventory.fluid.Fluids.LUBRICANT, 1000));
        var recipe = machine.recipe();
        h.assertTrue(recipe != null, "Steel bolts around a canister of NTM lubricant make a transmission");
        h.assertTrue(recipe.assemble(new MachineRecipe.Inventory(machine.kind, machine)).is(ProductionRegistry.item("transmission")), "The workbench makes one transmission");
        h.succeed();
    }

    private static MachineBlockEntity machine(GameTestHelper h, MachineKind kind) {
        var pos = h.absolutePos(new BlockPos(2, 2, 2));
        h.getLevel().setBlock(pos, ProductionRegistry.BLOCKS.get(kind).get().defaultBlockState(), 3);
        return (MachineBlockEntity) h.getLevel().getBlockEntity(pos);
    }
}
