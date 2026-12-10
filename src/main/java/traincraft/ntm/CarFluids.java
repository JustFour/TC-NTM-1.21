package traincraft.ntm;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.fluid.trait.FT_Combustible;
import com.hbm.inventory.fluid.trait.FT_Corrosive;

/**
 * Which NTM fluids a piece of rolling stock may carry.
 *
 * <p>The rules, as decided for this fork:
 * <ul>
 *   <li>Antimatter never rides a train: NTM's own tanks blow up when it is put in them.</li>
 *   <li>Molten fluids (1000&nbsp;°C and hotter: lava, corium, molten metals) and highly corrosive ones need the
 *       hazardous-cargo car; ordinary tank cars refuse them. Weak acids and hot steam ride ordinary cars.</li>
 *   <li>The hazardous-cargo car carries only those, the way the lava car only ever carried lava.</li>
 *   <li>B-units carry only locomotive fuel: NTM diesel (plain, cracked, reformed) and kerosene.</li>
 * </ul>
 */
public final class CarFluids {

    /** The temperature from which a fluid counts as molten, in NTM's degrees Celsius. */
    public static final int MOLTEN = 1000;

    /** What a tank car is built to carry. */
    public enum Kind {
        ORDINARY,
        HAZARDOUS,
        FUEL
    }

    private CarFluids() {}

    public static boolean isMolten(FluidType type) {
        return type.getTemperature() >= MOLTEN;
    }

    public static boolean isHighlyCorrosive(FluidType type) {
        FT_Corrosive corrosive = type.getTrait(FT_Corrosive.class);
        return corrosive != null && corrosive.isHighlyCorrosive();
    }

    /** Needs the hazardous-cargo car. */
    public static boolean isHazardous(FluidType type) {
        return isMolten(type) || isHighlyCorrosive(type);
    }

    /** Locomotive fuel: NTM diesel in all its grades, and kerosene in place of Traincraft's refined fuel. */
    public static boolean isFuel(FluidType type) {
        return type == Fluids.DIESEL
                || type == Fluids.DIESEL_CRACK
                || type == Fluids.DIESEL_REFORM
                || type == Fluids.DIESEL_CRACK_REFORM
                || type == Fluids.KEROSENE;
    }

    /** Plain diesel's combustion energy per bucket in NTM; the yardstick for the other fuels. */
    public static final long DIESEL_ENERGY = 1_370_000L;

    /** NTM combustion energy per bucket of {@code type}, 0 for something that does not burn. */
    public static long combustionEnergy(FluidType type) {
        if (type == null) {
            return 0;
        }
        FT_Combustible combustible = type.getTrait(FT_Combustible.class);
        return combustible == null ? 0 : combustible.getCombustionEnergy();
    }

    /**
     * How many mB of {@code type} a locomotive burns where it would burn {@code dieselMillibuckets} of plain diesel:
     * fuel with more energy lasts longer. Reformed diesel and kerosene come out at about 2.5x and 2.8x.
     */
    public static double burnEquivalent(FluidType type, double dieselMillibuckets) {
        long energy = combustionEnergy(type);
        long base = combustionEnergy(Fluids.DIESEL);
        if (energy <= 0) {
            return dieselMillibuckets;
        }
        return dieselMillibuckets * (base > 0 ? base : DIESEL_ENERGY) / energy;
    }

    /**
     * Whether a steam locomotive's firebox takes this item: coal-type fuel only, that is coal, charcoal and NTM's
     * coke, lignite, briquettes and coal powders (the {@code tc:steam_fuel} item tag). Wood, planks and lava do not.
     */
    public static boolean isSteamFuel(net.minecraft.world.item.ItemStack stack) {
        return !stack.isEmpty() && stack.is(STEAM_FUEL) && stack.getBurnTime(null) > 0;
    }

    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> STEAM_FUEL = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tc", "steam_fuel"));

    /**
     * Whether a car of this kind may be set to, or filled with, this fluid. {@link Fluids#NONE} is always allowed:
     * it is a blank identifier, which clears the car's type.
     */
    public static boolean allows(Kind kind, FluidType type) {
        if (type == null || type == Fluids.NONE) {
            return true;
        }
        if (type.isAntimatter()) {
            return false;
        }
        return switch (kind) {
            case ORDINARY -> !isHazardous(type);
            case HAZARDOUS -> isHazardous(type);
            case FUEL -> isFuel(type);
        };
    }

    /**
     * The name the diesel locomotives still use for their fuel until they burn NTM fluids directly: "Diesel" for
     * the diesel grades, "RefinedFuel" for kerosene, empty for anything else.
     */
    public static String legacyFuelName(FluidType type) {
        if (type == Fluids.KEROSENE) {
            return "RefinedFuel";
        }
        return isFuel(type) ? "Diesel" : "";
    }

    /** The NTM fluid behind one of Traincraft's own fuel names. */
    public static FluidType fromLegacyFuel(String name) {
        return switch (name) {
            case "Diesel" -> Fluids.DIESEL;
            case "RefinedFuel" -> Fluids.KEROSENE;
            default -> Fluids.NONE;
        };
    }

    /** The registry name the client is told, or empty for no fluid. */
    public static String id(FluidType type) {
        return type == null || type == Fluids.NONE ? "" : type.getRegistryName();
    }

    /** The fluid a synced registry name stands for, {@link Fluids#NONE} if none. */
    public static FluidType byId(String id) {
        if (id == null || id.isEmpty()) {
            return Fluids.NONE;
        }
        FluidType type = Fluids.byRegistryNameExact(id);
        return type == null ? Fluids.NONE : type;
    }
}
