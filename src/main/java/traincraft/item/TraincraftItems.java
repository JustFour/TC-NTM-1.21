package traincraft.item;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.core.Holder;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;

import traincraft.Traincraft;
import traincraft.bootstrap.ItemRegistry;

public final class TraincraftItems {

    public static final Map<String, DeferredHolder<Item, Item>> ITEMS = new LinkedHashMap<>();

    private static final Suit WORK_CLOTHES = new Suit(5, 1, 2, 2, 1, 25);
    private static final Suit COMPOSITE = new Suit(70, 2, 6, 5, 2, 50);

    private record Suit(int durability, int helmet, int chest, int legs, int boots, int enchantment) {
        ArmorMaterial material(String name, boolean dyed) {
            return new ArmorMaterial(Map.of(Type.HELMET, helmet, Type.CHESTPLATE, chest, Type.LEGGINGS, legs, Type.BOOTS, boots),
                    enchantment, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(net.minecraft.world.item.Items.LEATHER),
                    java.util.List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(Traincraft.MODID, name), "", dyed)), 0, 0);
        }
    }

    private static DeferredHolder<Item, Item> register(String name, Function<Item.Properties, Item> factory) {
        DeferredHolder<Item, Item> holder = ItemRegistry.ITEMS.register(name, id -> factory.apply(new Item.Properties()));
        ITEMS.put(name, holder);
        return holder;
    }

    private static DeferredHolder<Item, Item> plain(String name) {
        return register(name, Item::new);
    }

    private static DeferredHolder<Item, Item> armour(String name, Suit suit, Type type, String asset, int colour) {
        return register(name, properties -> {
            Item.Properties armour = properties.durability(type.getDurability(suit.durability()));
            var material = Holder.direct(suit.material(asset, colour != 0));
            if (colour != 0) {
                armour = armour.component(DataComponents.DYED_COLOR, new DyedItemColor(colour, true));
            }
            return suit == COMPOSITE ? new CompositeSuitItem(material, type, armour.rarity(Rarity.EPIC)) : new ArmorItem(material, type, armour);
        });
    }

    static {
        for (String name : new String[] {"steel_dust", "balloon", "propeller", "steam_engine", "copper_ingot", "copper_rail", "steel_rail",
                "reinforced_plastic", "reinforced_plates", "bolt", "wireless_transmitter", "ato_card"}) {
            plain(name);
        }
        register("chunk_loader_activator", properties -> new Item(properties.stacksTo(1).durability(10)));
        register("whistle", properties -> new WhistleItem(properties));
        register("recipe_book", properties -> new RecipeBookItem(properties.stacksTo(1)));
        register("admin_book", properties -> new AdminBookItem(properties.stacksTo(1)));
        register("track_debugger", properties -> new TrackDebuggerItem(properties.stacksTo(1)));
        register("composite_wrench", properties -> new WrenchItem(properties.stacksTo(1)));
        register("paintbrush", properties -> new PaintbrushItem(properties));
        register("airship", properties -> new ZeppelinItem(properties.stacksTo(5), true));
        register("zeppelin", properties -> new ZeppelinItem(properties.stacksTo(5), false));
        armour("overalls", WORK_CLOTHES, Type.LEGGINGS, "overalls", 0);
        armour("jacket", WORK_CLOTHES, Type.CHESTPLATE, "jacket", 0);
        armour("hat", WORK_CLOTHES, Type.HELMET, "hat", 0);
        armour("ticket_man_hat", WORK_CLOTHES, Type.HELMET, "ticket_man", 10465205);
        armour("ticket_man_jacket", WORK_CLOTHES, Type.CHESTPLATE, "ticket_man", 11483);
        armour("ticket_man_pants", WORK_CLOTHES, Type.LEGGINGS, "ticket_man", 14606046);
        armour("driver_hat", WORK_CLOTHES, Type.HELMET, "driver", 1337817);
        armour("driver_jacket", WORK_CLOTHES, Type.CHESTPLATE, "driver", 1337817);
        armour("driver_pants", WORK_CLOTHES, Type.LEGGINGS, "driver", 1390036);
        armour("composite_helmet", COMPOSITE, Type.HELMET, "composite", 1337817);
        armour("composite_jacket", COMPOSITE, Type.CHESTPLATE, "composite", 1337817);
        armour("composite_pants", COMPOSITE, Type.LEGGINGS, "composite", 1390036);
        armour("composite_boots", COMPOSITE, Type.BOOTS, "composite", 1390036);
    }

    public static Item item(String name) {
        return ITEMS.get(name).get();
    }

    public static void touch() {}

    private TraincraftItems() {}
}
