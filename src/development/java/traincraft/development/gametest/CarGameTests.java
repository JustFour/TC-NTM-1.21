package traincraft.development.gametest;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.GameType;
import traincraft.bootstrap.EntityRegistry;
import traincraft.bootstrap.ItemRegistry;
import traincraft.production.ProductionRegistry;
import traincraft.vehicle.coupling.StockContacts;
import traincraft.vehicle.entity.TankCartEntity;
import traincraft.vehicle.entity.TracksBuilderEntity;
import traincraft.vehicle.inventory.TracksBuilderMenu;
import traincraft.vehicle.item.PlayableStock;

final class CarGameTests {
    static void register(Map<String, Consumer<GameTestHelper>> tests) {
        tests.put("tank_cart_empties_bucket", CarGameTests::bucket);
        tests.put("tank_cart_drains_a_stack_bucket_by_bucket", CarGameTests::bucketStack);
        tests.put("b_unit_feeds_diesel", CarGameTests::bUnit);
        tests.put("work_cart_smelts", CarGameTests::smelts);
        tests.put("work_cart_seats_a_rider", CarGameTests::workCartSeats);
        tests.put("tracks_builder_lays_rail", CarGameTests::builder);
        tests.put("tracks_builder_lays_traincraft_track", CarGameTests::builderLaysTraincraftTrack);
        tests.put("tracks_builder_stops_over_air", CarGameTests::builderStopsOverAir);
        tests.put("tracks_builder_climbs_on_a_slope", CarGameTests::builderLaysSlope);
        tests.put("tracks_builder_keeps_digging", CarGameTests::builderKeepsDigging);
        tests.put("tracks_builder_toggles_chunk_loading", CarGameTests::builderTogglesChunkLoading);
        tests.put("hidden_stock_is_out_of_reach", CarGameTests::hiddenStockIsOutOfReach);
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

    private static void bucket(GameTestHelper h) {
        var cart = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 2, 2);
        cart.setItem(TankCartEntity.LOAD_IN, new ItemStack(Items.WATER_BUCKET));
        tick(cart, 8);
        h.assertTrue(cart.ntmTank().getFill() == 1000 && cart.ntmTank().getTankType() == com.hbm.inventory.fluid.Fluids.WATER,
                "A bucket is 1000 mB of water and types an unset car: " + cart.ntmTank().getFill());
        h.assertTrue(cart.getItem(TankCartEntity.LOAD_OUT).is(Items.BUCKET), "The empty bucket goes to the output slot");
        cart.setItem(TankCartEntity.LOAD_IN, new ItemStack(Items.LAVA_BUCKET));
        tick(cart, 8);
        h.assertTrue(cart.getItem(TankCartEntity.LOAD_IN).is(Items.LAVA_BUCKET) && cart.ntmTank().getFill() == 1000,
                "Lava stays out of a water tank");
        h.succeed();
    }

    private static void bucketStack(GameTestHelper h) {
        var cart = at(h, EntityRegistry.TANK_TANK_WAGON_US.get(), 2, 2);
        cart.fill(com.hbm.inventory.fluid.Fluids.WATER, 3000);
        cart.setItem(TankCartEntity.UNLOAD_IN, new ItemStack(Items.BUCKET, 3));
        tick(cart, 1);
        h.assertTrue(cart.ntmTank().getFill() == 2000, "One bucket per pass, not the whole stack: " + cart.ntmTank().getFill());
        h.assertTrue(cart.getItem(TankCartEntity.UNLOAD_IN).getCount() == 2 && cart.getItem(TankCartEntity.UNLOAD_OUT).is(Items.WATER_BUCKET),
                "Two empties stay, one full goes out");
        tick(cart, 8);
        h.assertTrue(cart.ntmTank().getFill() == 2000, "A full output slot holds the rest: " + cart.ntmTank().getFill());
        cart.setItem(TankCartEntity.UNLOAD_OUT, ItemStack.EMPTY);
        tick(cart, 1);
        h.assertTrue(cart.ntmTank().getFill() == 1000, "The next bucket follows once the slot is clear");
        h.succeed();
    }

    private static void bUnit(GameTestHelper h) {
        var unit = at(h, EntityRegistry.TANK_B_UNIT_EMDF7.get(), 2, 2);
        unit.setItem(TankCartEntity.LOAD_IN, new ItemStack(ProductionRegistry.item("diesel")));
        tick(unit, 8);
        h.assertTrue(unit.holdsFuel() && unit.ntmTank().getTankType() == com.hbm.inventory.fluid.Fluids.DIESEL
                && unit.getItem(TankCartEntity.LOAD_OUT).is(com.hbm.items.ModItems.canister_empty.get()), "A B-unit takes a canister as NTM diesel");
        var loco = at(h, EntityRegistry.LOCO_DIESEL_EMDF7.get(), 2, 4);
        loco.cartLinked1 = unit;
        loco.setEngineOn(true);
        tick(loco, 10);
        h.assertTrue(loco.getFuel() == 100 && loco.fuelType() == com.hbm.inventory.fluid.Fluids.DIESEL, "A coupled locomotive draws 100 mB every ten ticks");
        h.succeed();
    }

    private static void workCartSeats(GameTestHelper h) {
        var cart = at(h, EntityRegistry.WORK_WORK_CART.get(), 2, 2);
        var sneaking = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        sneaking.setShiftKeyDown(true);
        cart.interact(sneaking, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(sneaking.getVehicle() == null, "A sneaking click opens the cart rather than seating");
        var rider = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        cart.interact(rider, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(rider.getVehicle() == cart, "A plain click seats the player in the work cart");
        var freight = at(h, EntityRegistry.FREIGHT_CART_YELLOW.get(), 2, 4);
        var other = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        freight.interact(other, net.minecraft.world.InteractionHand.MAIN_HAND);
        h.assertTrue(other.getVehicle() == null, "A plain freight car still seats nobody");
        h.succeed();
    }

    private static void smelts(GameTestHelper h) {
        var cart = at(h, EntityRegistry.WORK_WORK_CART.get(), 2, 2);
        cart.setItem(0, new ItemStack(Items.RAW_IRON));
        cart.setItem(1, new ItemStack(Items.COAL));
        tick(cart, 202);
        h.assertTrue(cart.getItem(2).is(Items.IRON_INGOT), "Two hundred ticks smelt the ore");
        h.assertTrue(cart.isBurning() && cart.getItem(1).isEmpty(), "The coal is burning");
        h.succeed();
    }

    private static void builder(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 1, 2));
        for (int dx = 0; dx < 6; dx++) {
            for (int dy = 0; dy < (dx < 1 ? 2 : 3); dy++) {
                h.getLevel().setBlockAndUpdate(origin.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
            }
        }
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 1, 2);
        builder.setPos(builder.getX(), builder.getY() + 0.2 + traincraft.vehicle.entity.RollingStockEntity.Y_OFFSET, builder.getZ());
        builder.setItem(TracksBuilderEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(Items.RAIL, 16));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM, new ItemStack(Items.GRAVEL, 16));
        for (int cell = 0; cell < TracksBuilderEntity.TEMPLATE_WIDTH; cell++) {
            builder.setTemplateBlock(cell, Blocks.GRAVEL);
        }
        builder.setYRot(-90.0F);
        builder.setStarted(true);
        tick(builder, 3);
        var ahead = builder.railPosition().east();
        h.assertTrue(builder.getFuel() > 0 && builder.isWorking(), "Coal fuels the builder and it works once started");
        h.assertTrue(h.getLevel().getBlockState(ahead).getBlock() instanceof BaseRailBlock, "A rail goes down ahead");
        h.assertTrue(h.getLevel().getBlockState(ahead.below()).is(Blocks.GRAVEL), "The floor row goes under it");
        h.assertTrue(h.getLevel().getBlockState(ahead.below().south(2)).is(Blocks.GRAVEL), "The floor row spans five blocks");
        h.assertTrue(h.getLevel().getBlockState(ahead.above()).isAir(), "The tunnel is cleared");
        h.assertTrue(builder.getItem(TracksBuilderEntity.MATERIALS_FROM + 1).getCount() == 15, "One rail is consumed");
        h.assertTrue(builder.getItem(TracksBuilderEntity.MATERIALS_FROM).getCount() == 11, "Five floor blocks come out of the materials");
        h.succeed();
    }

    private static void builderStopsOverAir(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 1, 2));
        h.getLevel().setBlockAndUpdate(origin, Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(origin.above(), Blocks.STONE.defaultBlockState());
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 1, 2);
        builder.setPos(builder.getX(), builder.getY() + 0.2 + traincraft.vehicle.entity.RollingStockEntity.Y_OFFSET, builder.getZ());
        builder.setItem(TracksBuilderEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(Items.RAIL, 4));
        builder.setYRot(-90.0F);
        builder.setStarted(true);
        tick(builder, 3);
        var ahead = builder.railPosition().east();
        h.assertTrue(h.getLevel().getBlockState(ahead).isAir(), "A rail was laid over air");
        h.assertTrue(builder.status() == TracksBuilderEntity.Status.NO_FLOOR, "Status is not NO_FLOOR: " + builder.status());
        h.assertTrue(builder.getItem(TracksBuilderEntity.MATERIALS_FROM + 1).getCount() == 4, "A rail was consumed");
        h.succeed();
    }

    private static void builderLaysSlope(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 1, 2));
        for (int dx = 0; dx < 9; dx++) {
            h.getLevel().setBlockAndUpdate(origin.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(origin.offset(dx, 1, 0), Blocks.STONE.defaultBlockState());
        }
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 1, 2);
        builder.setPos(builder.getX(), builder.getY() + 0.2 + traincraft.vehicle.entity.RollingStockEntity.Y_OFFSET, builder.getZ());
        builder.setItem(TracksBuilderEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(traincraft.bootstrap.TrackItemRegistry.itemFor(traincraft.track.TrackType.SMALL_STRAIGHT), 5));
        builder.setYRot(-90.0F);
        builder.setStarted(true);
        builder.setPlannedHeight(builder.railPosition().getY() + 1);
        tick(builder, 2);
        h.assertTrue(builder.status() == TracksBuilderEntity.Status.NO_TRACK, "Five track items are not a six-block slope: " + builder.statusText());
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(traincraft.bootstrap.TrackItemRegistry.itemFor(traincraft.track.TrackType.SMALL_STRAIGHT), 8));
        builder.setStarted(true);
        tick(builder, 2);
        var ahead = builder.railPosition().east();
        h.assertTrue(
                h.getLevel().getBlockEntity(ahead) instanceof traincraft.track.block.TrackBlockEntity rail && rail.geometry().slope() != null,
                "A slope does not start ahead: " + h.getLevel().getBlockState(ahead));
        h.assertTrue(builder.getItem(TracksBuilderEntity.MATERIALS_FROM + 1).getCount() == 2, "The slope did not cost six track items");
        h.assertTrue(builder.status() == TracksBuilderEntity.Status.WORKING, "Status is " + builder.statusText());
        h.succeed();
    }

    private static void builderLaysTraincraftTrack(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 1, 2));
        for (int dx = 0; dx < 6; dx++) {
            h.getLevel().setBlockAndUpdate(origin.offset(dx, 0, 0), Blocks.STONE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(origin.offset(dx, 1, 0), Blocks.STONE.defaultBlockState());
        }
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 1, 2);
        builder.setPos(builder.getX(), builder.getY() + 0.2 + traincraft.vehicle.entity.RollingStockEntity.Y_OFFSET, builder.getZ());
        builder.setItem(TracksBuilderEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(traincraft.bootstrap.TrackItemRegistry.itemFor(traincraft.track.TrackType.SMALL_STRAIGHT), 4));
        builder.setYRot(-90.0F);
        builder.setStarted(true);
        tick(builder, 3);
        var ahead = builder.railPosition().east();
        h.assertTrue(h.getLevel().getBlockState(ahead).getBlock() instanceof traincraft.track.block.TrackBlock, "A small straight goes down ahead at rail level");
        h.assertTrue(builder.getItem(TracksBuilderEntity.MATERIALS_FROM + 1).getCount() == 3, "One track item is consumed");
        h.succeed();
    }

    /**
     * A working builder facing solid rock keeps digging and laying track with the collision
     * solver running, as it does in the level, instead of being derailed against the blocks its
     * own front end stands in before they are dug.
     */
    private static void builderKeepsDigging(GameTestHelper h) {
        var origin = h.absolutePos(new BlockPos(1, 2, 2));
        for (int dx = 0; dx < 13; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                h.getLevel().setBlockAndUpdate(origin.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                for (int dy = 1; dy <= 3; dy++) {
                    var state = dx < 3 ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState();
                    h.getLevel().setBlockAndUpdate(origin.offset(dx, dy, dz), state);
                }
            }
        }
        for (int dx = 0; dx < 3; dx++) {
            h.getLevel().setBlockAndUpdate(
                    origin.offset(dx, 1, 0), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST));
        }
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 2, 2);
        builder.setPos(builder.getX(), builder.getY() + 0.2 + traincraft.vehicle.entity.RollingStockEntity.Y_OFFSET, builder.getZ());
        builder.alignToTrackOnPlacement();
        h.assertTrue(builder.isOnStraightTrack(), "The builder did not settle on the straight");
        builder.setItem(TracksBuilderEntity.FUEL_SLOT, new ItemStack(Items.COAL));
        builder.setItem(TracksBuilderEntity.MATERIALS_FROM + 1, new ItemStack(Items.RAIL, 16));
        builder.setYRot(-90.0F);
        builder.setStarted(true);
        var start = builder.railPosition();
        for (int i = 0; i < 80; i++) {
            builder.tick();
            StockContacts.solve(List.of(builder));
        }
        h.assertTrue(!builder.isWrecked(), "The builder derailed against the rock it digs");
        h.assertTrue(builder.isWorking(), "The builder stopped working: " + builder.statusText());
        h.assertTrue(builder.getX() > start.getX() + 2.5, "The builder did not advance: " + builder.position());
        h.assertTrue(h.getLevel().getBlockState(start.east(3)).getBlock() instanceof BaseRailBlock, "No rail three blocks into the rock");
        h.assertTrue(h.getLevel().getBlockState(start.east(3).above()).isAir(), "The tunnel is not cleared");
        h.succeed();
    }

    private static void builderTogglesChunkLoading(GameTestHelper h) {
        var builder = at(h, EntityRegistry.PASSENGER_TRACKS_BUILDER.get(), 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var menu = new TracksBuilderMenu(0, player.getInventory(), builder);
        h.assertFalse(builder.isChunkLoading(), "The builder starts with chunk loading off");
        h.assertTrue(menu.clickMenuButton(player, TracksBuilderMenu.BUTTON_CHUNK_LOADING),
                "The chunks button turns chunk loading on");
        h.assertTrue(builder.isChunkLoading(), "Chunk loading is on");
        builder.tick();
        h.assertTrue(menu.clickMenuButton(player, TracksBuilderMenu.BUTTON_CHUNK_LOADING),
                "The chunks button turns chunk loading off again");
        h.assertFalse(builder.isChunkLoading(), "Chunk loading is off");
        h.succeed();
    }

    private static void hiddenStockIsOutOfReach(GameTestHelper h) {
        h.assertFalse(PlayableStock.playable(ItemRegistry.LOCO_STEAM_BR80.get()),
                "A locomotive whose model is not remade is out of reach");
        h.assertTrue(PlayableStock.playable(ItemRegistry.LOCO_ELECTRIC_VL10.get()),
                "A remade locomotive is in reach");
        h.assertTrue(PlayableStock.playable(ItemRegistry.PASSENGER_TRACKS_BUILDER.get()),
                "The tracks builder stays in reach");
        h.assertFalse(PlayableStock.playable(traincraft.item.TraincraftItems.ITEMS.get("zeppelin").get()),
                "The airship is out of reach");
        h.assertTrue(PlayableStock.playable(Items.IRON_INGOT), "Ordinary items are untouched");
        h.succeed();
    }
}
