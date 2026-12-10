package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.fluid.Fluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import traincraft.bootstrap.EntityRegistry;
import traincraft.ntm.CarFluids;
import traincraft.ntm.LoadingStationBlockEntity;
import traincraft.structure.DieselGeneratorBlockEntity;
import traincraft.structure.StructureRegistry;
import traincraft.vehicle.entity.DieselLocomotiveEntity;
import traincraft.vehicle.entity.LocomotiveEntity;
import traincraft.vehicle.entity.SteamLocomotiveEntity;
import traincraft.vehicle.entity.TenderEntity;
import traincraft.vehicle.simulation.CargoTank;

/** Phase 2 of the NTM fork: locomotives and the diesel generator on NTM fuel and water. */
final class NtmFuelGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ntm_diesel_takes_an_ntm_canister", NtmFuelGameTests::canister);
        tests.put("ntm_kerosene_lasts_longer_than_diesel", NtmFuelGameTests::kerosene);
        tests.put("ntm_old_diesel_save_becomes_kerosene", NtmFuelGameTests::dieselMigration);
        tests.put("ntm_steam_firebox_takes_coal_not_wood", NtmFuelGameTests::coalOnly);
        tests.put("ntm_old_steam_save_keeps_its_water", NtmFuelGameTests::steamMigration);
        tests.put("ntm_station_waters_a_tender", NtmFuelGameTests::tender);
        tests.put("ntm_station_fuels_a_diesel", NtmFuelGameTests::stationDiesel);
        tests.put("ntm_generator_takes_an_ntm_canister", NtmFuelGameTests::generator);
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

    private static ItemStack dieselCanister(GameTestHelper h) {
        ItemStack empty = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("hbm", "canister_empty")));
        ItemStack full = FluidContainerRegistry.INSTANCE.fullOf(empty, Fluids.DIESEL);
        h.assertFalse(full.isEmpty(), "NTM has a full diesel canister");
        return full;
    }

    private static void canister(GameTestHelper h) {
        DieselLocomotiveEntity loco = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 2, 2);
        ItemStack full = dieselCanister(h);
        int content = FluidContainerRegistry.INSTANCE.contentOf(full, Fluids.DIESEL);
        h.assertTrue(DieselLocomotiveEntity.acceptsFuel(full), "The fuel slot takes an NTM canister");
        loco.setItem(LocomotiveEntity.FUEL_SLOT, full);
        tick(loco, 8);
        h.assertTrue(loco.getFuel() == content && loco.fuelType() == Fluids.DIESEL,
                "The canister empties into the tank: " + loco.getFuel() + " of " + content);
        h.assertTrue(loco.getItem(LocomotiveEntity.FUEL_SLOT).isEmpty() && !loco.getItem(LocomotiveEntity.FUEL_SLOT + 1).isEmpty(),
                "The empty canister goes to the cargo");
        h.assertFalse(DieselLocomotiveEntity.acceptsFuel(new ItemStack(Items.WATER_BUCKET)), "Water is not fuel");
        h.succeed();
    }

    private static int burnedInOneInterval(DieselLocomotiveEntity loco) {
        int before = loco.getFuel();
        loco.setEngineOn(true);
        tick(loco, 100);
        return before - loco.getFuel();
    }

    private static void kerosene(GameTestHelper h) {
        DieselLocomotiveEntity diesel = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 1, 2);
        DieselLocomotiveEntity kerosene = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 3, 2);
        diesel.restoreFuel(10_000);
        kerosene.fuelTank().fill(Fluids.KEROSENE, 10_000, true);
        int byDiesel = burnedInOneInterval(diesel);
        int byKerosene = burnedInOneInterval(kerosene);
        h.assertTrue(byDiesel > 0 && byKerosene < byDiesel, "Kerosene burns slower: " + byKerosene + " vs " + byDiesel);
        double ratio = CarFluids.burnEquivalent(Fluids.KEROSENE, 1000) / 1000.0;
        h.assertTrue(ratio > 0.3 && ratio < 0.4, "Kerosene goes about 2.8 times as far: " + ratio);
        h.assertTrue(CarFluids.burnEquivalent(Fluids.DIESEL_REFORM, 1000) < 450, "Reformed diesel goes about 2.5 times as far");
        h.succeed();
    }

    private static void dieselMigration(GameTestHelper h) {
        DieselLocomotiveEntity old = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 2, 2);
        CompoundTag tag = new CompoundTag();
        old.saveWithoutId(tag);
        tag.remove("ntm");
        tag.putInt("tankAmount", 4000);
        tag.putString("tankFluid", "RefinedFuel");
        DieselLocomotiveEntity loaded = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 2, 2);
        loaded.load(tag);
        h.assertTrue(loaded.getFuel() == 4000 && loaded.fuelType() == Fluids.KEROSENE, "Old refined fuel becomes NTM kerosene");
        h.succeed();
    }

    private static void coalOnly(GameTestHelper h) {
        SteamLocomotiveEntity loco = at(h, EntityRegistry.LOCO_STEAM_BR80.get(), 2, 2);
        loco.setItem(LocomotiveEntity.FUEL_SLOT, new ItemStack(Items.OAK_PLANKS, 4));
        int before = loco.getFuel();
        tick(loco, 4);
        h.assertTrue(loco.getItem(LocomotiveEntity.FUEL_SLOT).getCount() == 4 && loco.getFuel() == before, "Planks stay out of the firebox");
        h.assertFalse(CarFluids.isSteamFuel(new ItemStack(Items.OAK_LOG)), "Wood is not steam fuel");
        h.assertTrue(CarFluids.isSteamFuel(new ItemStack(Items.COAL)) && CarFluids.isSteamFuel(new ItemStack(Items.CHARCOAL)), "Coal and charcoal are");
        ItemStack coke = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("hbm", "coke_coal")));
        h.assertTrue(CarFluids.isSteamFuel(coke) && coke.getBurnTime(null) > new ItemStack(Items.COAL).getBurnTime(null),
                "NTM coke is steam fuel and lasts longer than coal");
        loco.setItem(LocomotiveEntity.FUEL_SLOT, new ItemStack(Items.COAL, 2));
        tick(loco, 4);
        h.assertTrue(loco.getItem(LocomotiveEntity.FUEL_SLOT).getCount() < 2 && loco.getFuel() > before, "Coal goes in");
        h.succeed();
    }

    private static void steamMigration(GameTestHelper h) {
        SteamLocomotiveEntity old = at(h, EntityRegistry.LOCO_STEAM_BR80.get(), 2, 2);
        CompoundTag tag = new CompoundTag();
        old.saveWithoutId(tag);
        tag.remove("ntm");
        CargoTank water = new CargoTank(() -> 100_000);
        water.fill(3000);
        tag.put("tank", water.writeToNBT(h.getLevel().registryAccess(), new CompoundTag()));
        SteamLocomotiveEntity loaded = at(h, EntityRegistry.LOCO_STEAM_BR80.get(), 2, 2);
        loaded.load(tag);
        h.assertTrue(loaded.ntmTank().getFill() == 3000 && loaded.ntmTank().getTankType() == Fluids.WATER && loaded.getWater() == 3000,
                "Old water carries over: " + loaded.ntmTank().getFill());
        h.succeed();
    }

    private static LoadingStationBlockEntity station(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, StructureRegistry.LOADING_STATION.get());
        return (LoadingStationBlockEntity) h.getBlockEntity(pos);
    }

    private static void tender(GameTestHelper h) {
        LoadingStationBlockEntity station = station(h);
        TenderEntity tender = at(h, EntityRegistry.TENDER_HEAVY.get(), 2, 2);
        station.serve(tender);
        h.assertTrue(station.buffer().getTankType() == Fluids.WATER, "The buffer takes the tender's water type");
        station.buffer().setFill(3000);
        station.serve(tender);
        station.serve(tender);
        h.assertTrue(tender.ntmTank().getFill() == 2000, "The station waters the tender");
        tender.setItem(TenderEntity.WATER_SLOT, new ItemStack(Items.WATER_BUCKET));
        tick(tender, 8);
        h.assertTrue(tender.ntmTank().getFill() == 3000, "A bucket in the water slot goes in too: " + tender.ntmTank().getFill());
        h.assertFalse(tender.allows(Fluids.DIESEL), "A tender carries only water");
        h.succeed();
    }

    private static void stationDiesel(GameTestHelper h) {
        LoadingStationBlockEntity station = station(h);
        DieselLocomotiveEntity loco = at(h, EntityRegistry.LOCO_DIESEL_ES44.get(), 2, 2);
        station.buffer().setTankType(Fluids.DIESEL_REFORM);
        station.buffer().setFill(2000);
        station.serve(loco);
        h.assertTrue(loco.fuelTank().getFill() == 1000 && loco.fuelTank().getTankType() == Fluids.DIESEL_REFORM,
                "The station fuels an empty diesel locomotive");
        station.buffer().resetTank();
        station.buffer().setTankType(Fluids.WATER);
        station.buffer().setFill(1000);
        station.serve(loco);
        h.assertTrue(loco.fuelTank().getFill() == 1000 && loco.fuelTank().getTankType() == Fluids.DIESEL_REFORM,
                "Water never goes into a diesel tank");
        h.succeed();
    }

    private static void generator(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, StructureRegistry.DIESEL_GENERATOR.get());
        DieselGeneratorBlockEntity generator = (DieselGeneratorBlockEntity) h.getBlockEntity(pos);
        generator.setItem(DieselGeneratorBlockEntity.INPUT_SLOT, dieselCanister(h));
        h.succeedWhen(() -> {
            h.assertTrue(generator.diesel() > 0 && generator.fuelTank().getTankType() == Fluids.DIESEL, "The canister empties into the generator");
            h.assertFalse(generator.getItem(DieselGeneratorBlockEntity.OUTPUT_SLOT).isEmpty(), "The empty canister goes to the output");
        });
    }
}
