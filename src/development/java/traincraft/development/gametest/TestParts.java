package traincraft.development.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import traincraft.production.ProductionRegistry;

/** Traincraft part names as the assembly tests list them; bare steel now arrives as NTM steel plates. */
final class TestParts {
    static Item item(String name) {
        if (name.equals("steel_ingot")) return BuiltInRegistries.ITEM.get(ResourceLocation.parse("hbm:plate_steel"));
        if (name.equals("red_copper_wire")) return BuiltInRegistries.ITEM.get(ResourceLocation.parse("hbm:wire_fine_red_copper"));
        return ProductionRegistry.item(name);
    }

    private TestParts() {}
}
