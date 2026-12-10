package traincraft.development.gametest;

import java.util.Map;
import java.util.function.Consumer;

import com.hbm.api.energymk2.IBatteryItem;
import com.hbm.api.energymk2.PowerGraph;
import com.hbm.tileentity.machine.TileEntityMachineBattery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import traincraft.bootstrap.EntityRegistry;
import traincraft.ntm.OverheadWireBlockEntity;
import traincraft.structure.StructureRegistry;
import traincraft.vehicle.entity.Br185LocomotiveEntity;
import traincraft.vehicle.entity.ElectricLocomotiveEntity;
import traincraft.vehicle.entity.LocomotiveEntity;

/** Phase 3 of the NTM fork: electric locomotives on HE, and the overhead wire as part of NTM's cable network. */
final class NtmEnergyGameTests {

    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("ntm_electric_scale", NtmEnergyGameTests::scale);
        tests.put("ntm_electric_takes_an_ntm_battery", NtmEnergyGameTests::battery);
        tests.put("ntm_electric_rejects_redstone", NtmEnergyGameTests::redstone);
        tests.put("ntm_electric_runs_off_the_wire", NtmEnergyGameTests::wire);
        tests.put("ntm_electric_runs_off_a_mast_beside_the_track", NtmEnergyGameTests::mast);
        tests.put("ntm_electric_draws_at_work_and_idles_when_standing", NtmEnergyGameTests::draw);
        tests.put("ntm_old_electric_save_keeps_its_charge", NtmEnergyGameTests::migration);
        tests.put("ntm_mast_ignores_a_battery_beside_it", NtmEnergyGameTests::network);
        tests.put("ntm_masts_string_up_to_twelve_blocks", NtmEnergyGameTests::reach);
        tests.put("ntm_wired_masts_share_one_line", NtmEnergyGameTests::span);
        tests.put("ntm_mast_pole_stands_and_falls_with_the_mast", NtmEnergyGameTests::pole);
        tests.put("headlights_light_the_line_ahead", NtmEnergyGameTests::headlights);
    }

    private static Br185LocomotiveEntity loco(GameTestHelper h) {
        var loco = EntityRegistry.LOCO_ELECTRIC_BR185.get().create(h.getLevel());
        var p = h.absolutePos(new BlockPos(2, 3, 2));
        loco.setPos(p.getX() + .5, p.getY(), p.getZ() + .5);
        return loco;
    }

    private static void tick(LocomotiveEntity loco, int ticks) {
        for (int i = 0; i < ticks; i++) loco.tick();
    }

    private static void scale(GameTestHelper h) {
        var loco = loco(h);
        long draw = loco.drawPerTick();
        h.assertTrue(draw >= ElectricLocomotiveEntity.MIN_DRAW && draw <= ElectricLocomotiveEntity.MAX_DRAW,
                "A running electric draws like a big NTM machine: " + draw);
        h.assertTrue(loco.getMaxPower() >= 1_000_000L, "It carries millions of HE: " + loco.getMaxPower());
        h.succeed();
    }

    private static void battery(GameTestHelper h) {
        var loco = loco(h);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("hbm", "battery_lithium")));
        h.assertTrue(stack.getItem() instanceof IBatteryItem, "The NTM lithium battery is a battery");
        IBatteryItem battery = (IBatteryItem) stack.getItem();
        battery.setCharge(stack, battery.getMaxCharge(stack));
        long before = battery.getCharge(stack);
        h.assertTrue(ElectricLocomotiveEntity.acceptsEnergy(stack), "The slot takes it");
        loco.setItem(LocomotiveEntity.FUEL_SLOT, stack);
        tick(loco, 5);
        ItemStack after = loco.getItem(LocomotiveEntity.FUEL_SLOT);
        long given = before - battery.getCharge(after);
        h.assertTrue(given > 0 && loco.getPower() == given, "The battery discharges into the locomotive: " + given + " vs " + loco.getPower());
        h.assertTrue(after.is(stack.getItem()), "The battery stays in the slot");
        h.succeed();
    }

    private static void redstone(GameTestHelper h) {
        var loco = loco(h);
        h.assertFalse(ElectricLocomotiveEntity.acceptsEnergy(new ItemStack(Items.REDSTONE_BLOCK)), "Redstone is no longer a fuel");
        loco.setItem(LocomotiveEntity.FUEL_SLOT, new ItemStack(Items.REDSTONE_BLOCK, 2));
        tick(loco, 2);
        h.assertTrue(loco.getPower() == 0 && loco.getItem(LocomotiveEntity.FUEL_SLOT).getCount() == 2, "Nothing is taken");
        h.succeed();
    }

    /** A locomotive with its headlights on lights the line ahead, and takes the light away when switched off. */
    private static void headlights(GameTestHelper h) {
        var loco = loco(h);
        loco.setYRot(0.0F);
        loco.setLightsOn(true);
        loco.headlights().tick(loco);
        h.assertTrue(glows(h, loco) > 0, "The headlight lights the line ahead");
        loco.setLightsOn(false);
        loco.headlights().tick(loco);
        h.assertTrue(glows(h, loco) == 0, "Switched off, the light goes: " + glows(h, loco));
        h.succeed();
    }

    private static int glows(GameTestHelper h, net.minecraft.world.entity.Entity loco) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(loco.blockPosition().offset(-14, -2, -14), loco.blockPosition().offset(14, 3, 14))) {
            if (h.getLevel().getBlockState(p).is(StructureRegistry.HEADLIGHT_GLOW.get())) n++;
        }
        return n;
    }

    /** The pole is solid all the way up, and goes with the mast. */
    private static void pole(GameTestHelper h) {
        BlockPos mast = new BlockPos(1, 1, 1);
        h.setBlock(mast, StructureRegistry.OVERHEAD_WIRE.get());
        for (int i = 1; i <= traincraft.ntm.MastPoleBlock.HEIGHT; i++) {
            h.assertBlockPresent(StructureRegistry.MAST_POLE.get(), mast.above(i));
        }
        h.assertBlockNotPresent(StructureRegistry.MAST_POLE.get(), mast.above(traincraft.ntm.MastPoleBlock.HEIGHT + 1));
        h.setBlock(mast, net.minecraft.world.level.block.Blocks.AIR);
        for (int i = 1; i <= traincraft.ntm.MastPoleBlock.HEIGHT; i++) {
            h.assertBlockNotPresent(StructureRegistry.MAST_POLE.get(), mast.above(i));
        }
        h.succeed();
    }

    private static OverheadWireBlockEntity placeWire(GameTestHelper h, BlockPos at) {
        h.setBlock(at, StructureRegistry.OVERHEAD_WIRE.get());
        return (OverheadWireBlockEntity) h.getBlockEntity(at);
    }

    private static void wire(GameTestHelper h) {
        var loco = loco(h);
        OverheadWireBlockEntity wire = placeWire(h, new BlockPos(2, 6, 2));
        wire.setPower(OverheadWireBlockEntity.BUFFER);
        tick(loco, 1);
        long expected = Math.min(OverheadWireBlockEntity.BUFFER, loco.drawPerTick() * ElectricLocomotiveEntity.CHARGE_FACTOR);
        h.assertTrue(loco.getPower() == expected, "The pantograph draws from the wire: " + loco.getPower() + " of " + expected);
        h.assertTrue(wire.getPower() == OverheadWireBlockEntity.BUFFER - expected, "And the wire gives it up");
        h.succeed();
    }

    private static void mast(GameTestHelper h) {
        var loco = loco(h);
        loco.setYRot(0.0F);
        // The mast stands two blocks beside the rails (one free block between) and two along; its wire
        // hangs over the locomotive.
        OverheadWireBlockEntity wire = placeWire(h, new BlockPos(4, 3, 4));
        wire.setPower(OverheadWireBlockEntity.BUFFER);
        tick(loco, 1);
        h.assertTrue(loco.getPower() > 0, "A mast beside the track powers the locomotive: " + loco.getPower());
        h.succeed();
    }

    private static void draw(GameTestHelper h) {
        var loco = loco(h);
        loco.setPower(loco.getMaxPower());
        loco.setEngineOn(true);
        tick(loco, 10);
        long idle = loco.getMaxPower() - loco.getPower();
        h.assertTrue(idle == 10 * (loco.drawPerTick() / ElectricLocomotiveEntity.IDLE_DIVISOR),
                "A standing locomotive idles: " + idle);
        h.succeed();
    }

    private static void migration(GameTestHelper h) {
        var old = loco(h);
        CompoundTag tag = new CompoundTag();
        old.saveWithoutId(tag);
        tag.remove("power");
        tag.putInt("fuelTrain", LocomotiveEntity.MAX_FUEL / 2);
        var loaded = loco(h);
        loaded.load(tag);
        h.assertTrue(loaded.getPower() == loaded.getMaxPower() / 2, "Half a charge stays half a charge: " + loaded.getPower());
        h.succeed();
    }

    private static TileEntityMachineBattery battery(GameTestHelper h, BlockPos at) {
        Block batteryBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("hbm", "machine_battery"));
        h.setBlock(at, batteryBlock);
        TileEntityMachineBattery battery = (TileEntityMachineBattery) h.getBlockEntity(at);
        battery.redLow = 2; // output
        battery.setPower(battery.getMaxPower());
        return battery;
    }

    /** Wire two pylons the way NTM's wiring coil does. */
    private static void string(GameTestHelper h, BlockPos a, BlockPos b) {
        var first = (com.hbm.tileentity.network.TileEntityPylonBase) h.getBlockEntity(a);
        var second = (com.hbm.tileentity.network.TileEntityPylonBase) h.getBlockEntity(b);
        h.assertTrue(com.hbm.tileentity.network.TileEntityPylonBase.canConnect(first, second) == 0, "The coil can string " + a + " to " + b);
        first.addConnection(h.absolutePos(b));
        second.addConnection(h.absolutePos(a));
    }

    private static void span(GameTestHelper h) {
        BlockPos near = new BlockPos(1, 6, 1);
        BlockPos farPos = new BlockPos(1, 6, 7);
        OverheadWireBlockEntity mast = placeWire(h, near);
        OverheadWireBlockEntity far = placeWire(h, farPos);
        // A battery feeding a cable stands in for the substation: the near mast is wired to the cable, the far
        // mast to the near one.
        BlockPos cablePos = new BlockPos(3, 6, 3);
        h.setBlock(cablePos, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("hbm", "red_cable")));
        battery(h, new BlockPos(4, 6, 3));
        mast.addConnection(h.absolutePos(cablePos));
        string(h, near, farPos);
        h.succeedWhen(() -> h.assertTrue(far.getPower() > 0,
                "A mast six blocks down the wire is fed through the span: " + far.getPower()));
    }

    private static void network(GameTestHelper h) {
        BlockPos wirePos = new BlockPos(2, 6, 2);
        OverheadWireBlockEntity wire = placeWire(h, wirePos);
        h.assertTrue(PowerGraph.get(h.getLevel()).containsCell(h.absolutePos(wirePos).asLong()), "The mast is a cell of the power graph");
        battery(h, new BlockPos(3, 6, 2));
        h.runAfterDelay(40, () -> {
            h.assertTrue(wire.getPower() == 0, "A battery set against the pole does not feed it: " + wire.getPower());
            h.succeed();
        });
    }

    private static void reach(GameTestHelper h) {
        var a = placeWire(h, new BlockPos(1, 6, 1));
        var b = placeWire(h, new BlockPos(1, 6, 13));
        var c = placeWire(h, new BlockPos(1, 6, 15));
        h.assertTrue(com.hbm.tileentity.network.TileEntityPylonBase.canConnect(a, b) == 0, "Masts twelve blocks apart can be strung");
        h.assertTrue(com.hbm.tileentity.network.TileEntityPylonBase.canConnect(a, c) == 3, "Masts fourteen blocks apart cannot");
        Block substationBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("hbm", "substation"));
        var substation = new com.hbm.tileentity.network.TileEntitySubstation(h.absolutePos(new BlockPos(7, 2, 1)), substationBlock.defaultBlockState());
        h.assertTrue(com.hbm.tileentity.network.TileEntityPylonBase.canConnect(a, substation) == 0, "A substation six blocks off can feed a mast");
        h.succeed();
    }
}
