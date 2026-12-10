package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.hbm.inventory.fluid.FluidType;
import com.hbm.inventory.fluid.Fluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;

import traincraft.bootstrap.EntityRegistry;
import traincraft.ntm.CarFluids;
import traincraft.ntm.LoadingStationBlockEntity;
import traincraft.production.ProductionRegistry;
import traincraft.structure.StructureRegistry;
import traincraft.vehicle.entity.TankCartEntity;

/** The NTM fork's tank cars: what each car may carry, old saves, accidents and the loading station. */
final class NtmGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ntm_cars_carry_what_they_may", NtmGameTests::rules);
        tests.put("ntm_ordinary_car_refuses_lava", NtmGameTests::refusesLava);
        tests.put("ntm_old_fuel_save_becomes_ntm_diesel", NtmGameTests::migration);
        tests.put("ntm_flammable_spill_burns", NtmGameTests::flammableSpill);
        tests.put("ntm_water_spill_does_not_burn", NtmGameTests::waterSpill);
        tests.put("ntm_station_fills_a_standing_car", NtmGameTests::stationFills);
        tests.put("ntm_station_drains_a_standing_car", NtmGameTests::stationDrains);
    }

    private static <T extends Entity> T at(GameTestHelper h, EntityType<T> type, int x, int z) {
        T entity = type.create(h.getLevel());
        var p = h.absolutePos(new BlockPos(x, 3, z));
        entity.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
        return entity;
    }

    private static void tick(Entity entity, int ticks) {
        for (int i = 0; i < ticks; i++) entity.tick();
    }

    private static void rules(GameTestHelper h) {
        TankCartEntity ordinary = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 1, 1);
        TankCartEntity lava = at(h, EntityRegistry.TANK_TANK_CART_LAVA.get(), 1, 3);
        TankCartEntity bUnit = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 3, 1);

        h.assertTrue(CarFluids.isMolten(Fluids.LAVA), "Lava is hot enough to count as molten: " + Fluids.LAVA.getTemperature());
        h.assertTrue(ordinary.allows(Fluids.WATER) && ordinary.allows(Fluids.DIESEL), "An ordinary car takes water and diesel");
        h.assertFalse(ordinary.allows(Fluids.LAVA), "An ordinary car refuses molten cargo");
        h.assertTrue(lava.allows(Fluids.LAVA), "The lava car takes molten cargo");
        h.assertFalse(lava.allows(Fluids.WATER), "The lava car takes only hazardous cargo");
        h.assertTrue(bUnit.allows(Fluids.DIESEL) && bUnit.allows(Fluids.KEROSENE), "A B-unit takes diesel and kerosene");
        h.assertFalse(bUnit.allows(Fluids.WATER), "A B-unit takes only fuel");
        for (TankCartEntity car : new TankCartEntity[] {ordinary, lava, bUnit}) {
            h.assertFalse(car.allows(Fluids.AMAT), "No car carries antimatter");
        }
        FluidType acid = null;
        for (FluidType type : Fluids.getAll()) {
            if (CarFluids.isHighlyCorrosive(type) && !CarFluids.isMolten(type) && !type.isAntimatter()) {
                acid = type;
                break;
            }
        }
        if (acid != null) {
            h.assertFalse(ordinary.allows(acid), "An ordinary car refuses " + acid.getRegistryName());
            h.assertTrue(lava.allows(acid), "The lava car takes " + acid.getRegistryName());
        }
        h.succeed();
    }

    private static void refusesLava(GameTestHelper h) {
        TankCartEntity cart = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 2, 2);
        cart.setItem(TankCartEntity.LOAD_IN, new ItemStack(Items.LAVA_BUCKET));
        tick(cart, 4);
        h.assertTrue(cart.ntmTank().getFill() == 0 && cart.ntmTank().getTankType() == Fluids.NONE, "Lava never gets in");
        h.assertTrue(cart.getItem(TankCartEntity.LOAD_IN).is(Items.LAVA_BUCKET), "The bucket stays where it was put");
        h.assertTrue(cart.fill(Fluids.LAVA, 1000) == 0, "Nor through the API");
        h.succeed();
    }

    private static void migration(GameTestHelper h) {
        TankCartEntity old = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        old.setItem(0, new ItemStack(ProductionRegistry.item("diesel")));
        CompoundTag tag = new CompoundTag();
        old.saveWithoutId(tag);
        tag.remove("ntm");
        tag.putInt("fuelAmount", 5000);
        tag.putString("fuelName", "Diesel");

        TankCartEntity loaded = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        loaded.load(tag);
        h.assertTrue(loaded.ntmTank().getFill() == 5000 && loaded.ntmTank().getTankType() == Fluids.DIESEL,
                "Old canister fuel becomes NTM diesel: " + loaded.ntmTank().getFill());
        h.assertTrue(loaded.getItem(TankCartEntity.LOAD_IN).is(ProductionRegistry.item("diesel")) && loaded.getItem(0).isEmpty(),
                "The old input slot moves to the load slot");

        CompoundTag again = new CompoundTag();
        loaded.saveWithoutId(again);
        TankCartEntity reloaded = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        reloaded.load(again);
        h.assertTrue(reloaded.ntmTank().getFill() == 5000 && reloaded.ntmTank().getTankType() == Fluids.DIESEL, "The NTM tank saves and loads");
        h.succeed();
    }

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            }
        }
    }

    private static int fires(GameTestHelper h) {
        int fires = 0;
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                for (int y = 2; y < 5; y++) {
                    if (h.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof BaseFireBlock) fires++;
                }
            }
        }
        return fires;
    }

    private static void flammableSpill(GameTestHelper h) {
        floor(h);
        TankCartEntity unit = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        unit.fill(Fluids.DIESEL, 40_000);
        unit.spill(h.getLevel());
        h.assertTrue(unit.ntmTank().getFill() == 0, "The cargo is lost");
        h.assertTrue(fires(h) > 0, "Diesel catches fire around the car");
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                h.assertBlockPresent(Blocks.STONE, new BlockPos(x, 2, z));
            }
        }
        h.succeed();
    }

    private static void waterSpill(GameTestHelper h) {
        floor(h);
        TankCartEntity cart = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 2, 2);
        cart.fill(Fluids.WATER, 40_000);
        cart.spill(h.getLevel());
        h.assertTrue(cart.ntmTank().getFill() == 0 && fires(h) == 0, "Water spills without fire");
        h.succeed();
    }

    private static LoadingStationBlockEntity station(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, StructureRegistry.LOADING_STATION.get());
        return (LoadingStationBlockEntity) h.getBlockEntity(pos);
    }

    private static int signal(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        return h.getLevel().getBlockState(pos).getSignal(h.getLevel(), pos, Direction.UP);
    }

    private static void stationFills(GameTestHelper h) {
        LoadingStationBlockEntity station = station(h);
        TankCartEntity cart = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 2, 2);
        cart.ntmTank().setTankType(Fluids.WATER);
        station.serve(cart);
        h.assertTrue(station.buffer().getTankType() == Fluids.WATER, "An empty buffer takes the car's type");
        station.buffer().setFill(5000);
        for (int i = 0; i < 3; i++) station.serve(cart);
        h.assertTrue(cart.ntmTank().getFill() == 3 * LoadingStationBlockEntity.RATE && station.buffer().getFill() == 2000,
                "The station pumps a thousand a tick: " + cart.ntmTank().getFill());
        h.assertTrue(signal(h) == 0, "No signal before the car is full");
        cart.fill(Fluids.WATER, cart.ntmTank().getMaxFill());
        station.serve(cart);
        h.assertTrue(station.signal() && signal(h) == 15, "A full car gives a signal");
        station.serve(null);
        h.assertTrue(!station.signal(), "No car, no signal");

        TankCartEntity lava = at(h, EntityRegistry.TANK_TANK_CART_LAVA.get(), 2, 2);
        lava.ntmTank().setTankType(Fluids.LAVA);
        station.serve(lava);
        h.assertTrue(lava.ntmTank().getFill() == 0, "A buffer of water does not go into a lava car");
        h.succeed();
    }

    private static void stationDrains(GameTestHelper h) {
        LoadingStationBlockEntity station = station(h);
        station.setDraining(true);
        TankCartEntity unit = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        unit.fill(Fluids.DIESEL, 2500);
        station.serve(unit);
        station.serve(unit);
        h.assertTrue(unit.ntmTank().getFill() == 500 && station.buffer().getFill() == 2000 && station.buffer().getTankType() == Fluids.DIESEL,
                "The station drains a thousand a tick into its buffer");
        h.assertFalse(station.signal(), "Not empty yet");
        station.serve(unit);
        h.assertTrue(unit.ntmTank().getFill() == 0 && station.signal(), "An empty car gives a signal in drain mode");
        h.assertTrue(station.getDemand(Fluids.DIESEL, 0) == 0 && station.getFluidAvailable(Fluids.DIESEL, 0) == 2500,
                "In drain mode the station offers to the network and takes nothing");
        h.succeed();
    }
}
