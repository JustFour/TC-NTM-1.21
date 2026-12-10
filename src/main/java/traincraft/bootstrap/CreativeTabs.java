package traincraft.bootstrap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import traincraft.Traincraft;
import traincraft.item.TraincraftItems;
import traincraft.vehicle.item.PlayableStock;
import traincraft.vehicle.item.RollingStockItem;

/**
 * Two tabs: everything that is not a train (track, masts and machines, decor, tools and parts), and the stock whose
 * models have been remade. Every other vehicle stays out of reach until its model is; see {@link PlayableStock}.
 */
public final class CreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Traincraft.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
            TABS.register(
                    "main",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tc.main"))
                            .icon(() -> new ItemStack(TrackItemRegistry.ITEMS.getEntries().iterator().next().get()))
                            .displayItems((parameters, output) -> {
                                Consumer<Item> add = item -> {
                                    ItemStack stack = new ItemStack(item);
                                    if (!PlayableStock.isStock(item) && !traincraft.ntm.LegacyItems.hidden(item)) {
                                        output.accept(stack);
                                    }
                                };
                                // Track first: none of the rest is any use without it.
                                TrackItemRegistry.ITEMS.getEntries().forEach(item -> add.accept(item.get()));
                                traincraft.structure.StructureRegistry.ITEMS.values().forEach(item -> add.accept(item.get()));
                                traincraft.production.ProductionRegistry.ITEMS.values().forEach(item -> add.accept(item.get()));
                                TraincraftItems.ITEMS.values().forEach(item -> add.accept(item.get()));
                                add.accept(ItemRegistry.STAKE.get());
                                add.accept(traincraft.structure.FluidRegistry.DIESEL.bucket().get());
                                add.accept(traincraft.structure.FluidRegistry.REFINED_FUEL.bucket().get());
                                // The shield that lays the line is the one piece of stock in reach without a remade model.
                                output.accept(ItemRegistry.PASSENGER_TRACKS_BUILDER.get());
                            })
                            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> REMADE_TAB =
            TABS.register(
                    "remade",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tc.remade"))
                            .icon(() -> new ItemStack(ItemRegistry.LOCO_ELECTRIC_VL10.get()))
                            .withTabsBefore(MAIN.getId())
                            .displayItems((parameters, output) -> {
                                Map<String, Item> stock = stock();
                                List<String> names = new ArrayList<>(stock.keySet());
                                names.retainAll(PlayableStock.REMADE);
                                for (String name : StockOrder.order(names)) {
                                    output.accept(stock.get(name));
                                }
                            })
                            .build());

    /** Every rolling stock item by registry name, in registry order. */
    private static Map<String, Item> stock() {
        Map<String, Item> stock = new LinkedHashMap<>();
        ItemRegistry.ITEMS.getEntries().forEach(holder -> {
            Item item = holder.get();
            if (item instanceof RollingStockItem && !traincraft.ntm.LegacyItems.hidden(item)) {
                stock.put(BuiltInRegistries.ITEM.getKey(item).getPath(), item);
            }
        });
        return stock;
    }

    private CreativeTabs() {}
}
